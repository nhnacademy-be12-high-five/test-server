package com.nhnacademy.member_server.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nhnacademy.member_server.dto.request.MemberUpdateRequest;
import com.nhnacademy.member_server.dto.response.MemberResponse;
import com.nhnacademy.member_server.entity.Gender;
import com.nhnacademy.member_server.entity.Grade;
import com.nhnacademy.member_server.entity.Member;
import com.nhnacademy.member_server.entity.Role;
import com.nhnacademy.member_server.entity.Status;
import com.nhnacademy.member_server.repository.MemberRepository;
import com.nhnacademy.member_server.service.impl.MemberServiceImpl;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberServiceImplTest {

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private MemberServiceImpl memberService;

    @Test
    @DisplayName("회원 탈퇴 성공")
    void withdraw_Success() {
        // given
        Long memberId = 1L;
        Member member = Member.builder()
                .id(memberId)
                .loginId("testUser")
                .status(Status.ACTIVE)
                .build();

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        memberService.withdraw(memberId);

        // then
        assertThat(member.getStatus()).isEqualTo(Status.WITHDRAWAL);
    }

    @Test
    @DisplayName("회원 탈퇴 실패 - 회원 없음")
    void withdraw_MemberNotFound_ThrowsException() {
        // given
        Long memberId = 999L;

        when(memberRepository.findById(memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> memberService.withdraw(memberId))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("회원을 찾을 수 없습니다");
    }

    @Test
    @DisplayName("회원 조회 성공")
    void getMember_Success() {
        // given
        Long memberId = 1L;
        Grade grade = new Grade();
        grade.setGradeName("GENERAL");

        Member member = Member.builder()
                .id(memberId)
                .loginId("testUser")
                .name("홍길동")
                .email("test@test.com")
                .phone("010-1234-5678")
                .gender(Gender.MALE)
                .birthDate(LocalDate.of(1990, 1, 1))
                .role(Role.USER)
                .status(Status.ACTIVE)
                .currentPoint(10000L)
                .grade(grade)
                .build();

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        MemberResponse response = memberService.getMember(memberId);

        // then
        assertThat(response.loginId()).isEqualTo("testUser");
        assertThat(response.name()).isEqualTo("홍길동");
        assertThat(response.email()).isEqualTo("test@test.com");
        assertThat(response.currentPoint()).isEqualTo(10000L);
    }

    @Test
    @DisplayName("회원 조회 실패 - 회원 없음")
    void getMember_NotFound_ThrowsException() {
        // given
        Long memberId = 999L;

        when(memberRepository.findById(memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> memberService.getMember(memberId))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("존재하지 않는 member 조회");
    }

    @Test
    @DisplayName("회원 정보 수정 성공 - 이메일만 변경")
    void updateMember_EmailOnly_Success() {
        // given
        Long memberId = 1L;
        Member member = Member.builder()
                .id(memberId)
                .email("old@test.com")
                .phone("010-1111-2222")
                .gender(Gender.MALE)
                .build();

        MemberUpdateRequest request = new MemberUpdateRequest();
        request.setEmail("new@test.com");

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        MemberResponse response = memberService.updateMember(memberId, request);

        // then
        assertThat(member.getEmail()).isEqualTo("new@test.com");
        assertThat(member.getPhone()).isEqualTo("010-1111-2222"); // unchanged
    }

    @Test
    @DisplayName("회원 정보 수정 성공 - 전화번호만 변경")
    void updateMember_PhoneOnly_Success() {
        // given
        Long memberId = 1L;
        Member member = Member.builder()
                .id(memberId)
                .email("test@test.com")
                .phone("010-1111-2222")
                .gender(Gender.FEMALE)
                .build();

        MemberUpdateRequest request = new MemberUpdateRequest();
        request.setPhone("010-9999-8888");

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        MemberResponse response = memberService.updateMember(memberId, request);

        // then
        assertThat(member.getPhone()).isEqualTo("010-9999-8888");
        assertThat(member.getEmail()).isEqualTo("test@test.com"); // unchanged
    }

    @Test
    @DisplayName("회원 정보 수정 성공 - 성별만 변경")
    void updateMember_GenderOnly_Success() {
        // given
        Long memberId = 1L;
        Member member = Member.builder()
                .id(memberId)
                .email("test@test.com")
                .phone("010-1111-2222")
                .gender(Gender.MALE)
                .build();

        MemberUpdateRequest request = new MemberUpdateRequest();
        request.setGender(Gender.FEMALE);

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        MemberResponse response = memberService.updateMember(memberId, request);

        // then
        assertThat(member.getGender()).isEqualTo(Gender.FEMALE);
    }

    @Test
    @DisplayName("회원 정보 수정 성공 - 모든 필드 변경")
    void updateMember_AllFields_Success() {
        // given
        Long memberId = 1L;
        Grade grade = new Grade();
        grade.setGradeName("VIP");

        Member member = Member.builder()
                .id(memberId)
                .loginId("testUser")
                .name("홍길동")
                .email("old@test.com")
                .phone("010-1111-2222")
                .gender(Gender.MALE)
                .currentPoint(5000L)
                .grade(grade)
                .build();

        MemberUpdateRequest request = new MemberUpdateRequest();
        request.setEmail("new@test.com");
        request.setPhone("010-9999-8888");
        request.setGender(Gender.FEMALE);

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        MemberResponse response = memberService.updateMember(memberId, request);

        // then
        assertThat(member.getEmail()).isEqualTo("new@test.com");
        assertThat(member.getPhone()).isEqualTo("010-9999-8888");
        assertThat(member.getGender()).isEqualTo(Gender.FEMALE);
    }

    @Test
    @DisplayName("회원 정보 수정 성공 - 변경 사항 없음")
    void updateMember_NoChanges_Success() {
        // given
        Long memberId = 1L;
        Member member = Member.builder()
                .id(memberId)
                .email("test@test.com")
                .phone("010-1111-2222")
                .gender(Gender.MALE)
                .build();

        MemberUpdateRequest request = new MemberUpdateRequest();
        // no fields set

        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));

        // when
        MemberResponse response = memberService.updateMember(memberId, request);

        // then
        assertThat(member.getEmail()).isEqualTo("test@test.com");
        assertThat(member.getPhone()).isEqualTo("010-1111-2222");
        assertThat(member.getGender()).isEqualTo(Gender.MALE);
    }

    @Test
    @DisplayName("회원 정보 수정 실패 - 회원 없음")
    void updateMember_NotFound_ThrowsException() {
        // given
        Long memberId = 999L;
        MemberUpdateRequest request = new MemberUpdateRequest();
        request.setEmail("new@test.com");

        when(memberRepository.findById(memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> memberService.updateMember(memberId, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("존재하지 않는 member 조회");
    }
}