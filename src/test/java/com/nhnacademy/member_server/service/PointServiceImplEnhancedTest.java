package com.nhnacademy.member_server.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nhnacademy.member_server.dto.request.PointEarnRequest;
import com.nhnacademy.member_server.dto.request.PointTransactionRequest;
import com.nhnacademy.member_server.dto.response.PointBalanceResponse;
import com.nhnacademy.member_server.dto.response.PointHistoryResponse;
import com.nhnacademy.member_server.entity.Grade;
import com.nhnacademy.member_server.entity.Member;
import com.nhnacademy.member_server.entity.PointEventType;
import com.nhnacademy.member_server.entity.PointHistory;
import com.nhnacademy.member_server.entity.PointPolicy;
import com.nhnacademy.member_server.exception.BusinessException;
import com.nhnacademy.member_server.exception.ErrorCode;
import com.nhnacademy.member_server.repository.MemberRepository;
import com.nhnacademy.member_server.repository.PointHistoryRepository;
import com.nhnacademy.member_server.repository.PointPolicyRepository;
import com.nhnacademy.member_server.service.impl.PointServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class PointServiceImplEnhancedTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PointHistoryRepository pointHistoryRepository;

    @Mock
    private PointPolicyRepository pointPolicyRepository;

    @InjectMocks
    private PointServiceImpl pointService;

    @Test
    @DisplayName("포인트 적립 - 주문 적립, 등급별 비율 적용")
    void earnPoint_OrderWithGradeRate_Success() {
        // given
        Grade vipGrade = new Grade();
        vipGrade.setPointRate(BigDecimal.valueOf(0.1)); // 10%

        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(10000L);
        member.setGrade(vipGrade);

        PointEarnRequest request = new PointEarnRequest(1L, 100L, 50000L, PointEventType.ORDER);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));

        // when
        Long result = pointService.earnPoint(request);

        // then
        assertThat(result).isEqualTo(15000L); // 10000 + (50000 * 0.1)
        assertThat(member.getCurrentPoint()).isEqualTo(15000L);
        verify(pointHistoryRepository).save(any(PointHistory.class));
    }

    @Test
    @DisplayName("포인트 적립 - 리뷰 적립 (고정 금액)")
    void earnPoint_Review_Success() {
        // given
        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(5000L);

        PointPolicy policy = new PointPolicy();
        policy.setReviewPoint(200L);

        PointEarnRequest request = new PointEarnRequest(1L, null, null, PointEventType.REVIEW);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(pointPolicyRepository.findTopByOrderByUpdatedAtDesc()).thenReturn(policy);

        // when
        Long result = pointService.earnPoint(request);

        // then
        assertThat(result).isEqualTo(5200L); // 5000 + 200
        verify(pointHistoryRepository).save(any(PointHistory.class));
    }

    @Test
    @DisplayName("포인트 적립 - 사진 리뷰 적립")
    void earnPoint_PhotoReview_Success() {
        // given
        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(8000L);

        PointPolicy policy = new PointPolicy();
        policy.setPhotoPoint(500L);

        PointEarnRequest request = new PointEarnRequest(1L, null, null, PointEventType.PHOTO_REVIEW);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(pointPolicyRepository.findTopByOrderByUpdatedAtDesc()).thenReturn(policy);

        // when
        Long result = pointService.earnPoint(request);

        // then
        assertThat(result).isEqualTo(8500L);
    }

    @Test
    @DisplayName("포인트 적립 - 회원가입 적립")
    void earnPoint_Signup_Success() {
        // given
        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(0L);

        PointPolicy policy = new PointPolicy();
        policy.setSignupPoint(5000L);

        PointEarnRequest request = new PointEarnRequest(1L, null, null, PointEventType.SIGNUP);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(pointPolicyRepository.findTopByOrderByUpdatedAtDesc()).thenReturn(policy);

        // when
        Long result = pointService.earnPoint(request);

        // then
        assertThat(result).isEqualTo(5000L);
    }

    @Test
    @DisplayName("포인트 적립 실패 - 회원 없음")
    void earnPoint_MemberNotFound_ThrowsException() {
        // given
        PointEarnRequest request = new PointEarnRequest(999L, null, null, PointEventType.REVIEW);

        when(memberRepository.findById(999L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> pointService.earnPoint(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("포인트 적립 실패 - 주문 적립인데 orderId 없음")
    void earnPoint_OrderWithoutOrderId_ThrowsException() {
        // given
        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(10000L);

        PointEarnRequest request = new PointEarnRequest(1L, null, 50000L, PointEventType.ORDER);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));

        // when & then
        assertThatThrownBy(() -> pointService.earnPoint(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.POINT_NOT_ORDER_ID);
    }

    @Test
    @DisplayName("포인트 적립 실패 - 정책 없음")
    void earnPoint_NoPolicyFound_ThrowsException() {
        // given
        Member member = new Member();
        member.setId(1L);

        PointEarnRequest request = new PointEarnRequest(1L, null, null, PointEventType.REVIEW);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
        when(pointPolicyRepository.findTopByOrderByUpdatedAtDesc()).thenReturn(null);

        // when & then
        assertThatThrownBy(() -> pointService.earnPoint(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.POINT_NOT_POLICY);
    }

    @Test
    @DisplayName("포인트 잔액 조회 성공")
    void getBalance_Success() {
        // given
        Long memberId = 1L;
        Member member = new Member();
        member.setId(memberId);
        member.setCurrentPoint(35000L);

        when(memberRepository.readById(memberId)).thenReturn(Optional.of(member));

        // when
        PointBalanceResponse response = pointService.getBalance(memberId);

        // then
        assertThat(response.memberId()).isEqualTo(1L);
        assertThat(response.currentPoint()).isEqualTo(35000L);
    }

    @Test
    @DisplayName("포인트 잔액 조회 실패 - 회원 없음")
    void getBalance_MemberNotFound_ThrowsException() {
        // given
        Long memberId = 999L;

        when(memberRepository.readById(memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> pointService.getBalance(memberId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("포인트 이력 조회 성공")
    void getHistory_Success() {
        // given
        Long memberId = 1L;
        Member member = new Member();
        member.setId(memberId);

        PointHistory history1 = new PointHistory(100L, member, 1000L, "적립", 51000L);
        PointHistory history2 = new PointHistory(101L, member, -500L, "사용", 50500L);

        Pageable pageable = PageRequest.of(0, 10);
        Page<PointHistory> historyPage = new PageImpl<>(Arrays.asList(history1, history2));

        when(memberRepository.readById(memberId)).thenReturn(Optional.of(member));
        when(pointHistoryRepository.findAllByMemberId(eq(memberId), any(Pageable.class)))
                .thenReturn(historyPage);

        // when
        Page<PointHistoryResponse> result = pointService.getHistory(memberId, pageable);

        // then
        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).amount()).isEqualTo(1000L);
        assertThat(result.getContent().get(1).amount()).isEqualTo(-500L);
    }

    @Test
    @DisplayName("포인트 이력 조회 실패 - 회원 없음")
    void getHistory_MemberNotFound_ThrowsException() {
        // given
        Long memberId = 999L;
        Pageable pageable = PageRequest.of(0, 10);

        when(memberRepository.readById(memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> pointService.getHistory(memberId, pageable))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.MEMBER_NOT_FOUND);
    }

    @Test
    @DisplayName("포인트 사용 실패 - orderId 없음")
    void usePoint_NoOrderId_ThrowsException() {
        // given
        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(10000L);

        PointTransactionRequest request = new PointTransactionRequest(1L, 5000L, null);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));

        // when & then
        assertThatThrownBy(() -> pointService.usePoint(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.POINT_NOT_ORDER_ID);
    }

    @Test
    @DisplayName("포인트 환불 실패 - orderId 없음")
    void revertPoint_NoOrderId_ThrowsException() {
        // given
        Member member = new Member();
        member.setId(1L);
        member.setCurrentPoint(5000L);

        PointTransactionRequest request = new PointTransactionRequest(1L, 1000L, null);

        when(memberRepository.findById(1L)).thenReturn(Optional.of(member));

        // when & then
        assertThatThrownBy(() -> pointService.revertPoint(request))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.POINT_NOT_ORDER_ID);
    }
}