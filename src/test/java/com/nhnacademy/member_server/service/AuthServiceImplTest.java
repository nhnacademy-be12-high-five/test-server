package com.nhnacademy.member_server.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nhnacademy.member_server.dto.request.MemberCreateRequest;
import com.nhnacademy.member_server.dto.response.TokenDto;
import com.nhnacademy.member_server.entity.Gender;
import com.nhnacademy.member_server.entity.Grade;
import com.nhnacademy.member_server.entity.Member;
import com.nhnacademy.member_server.entity.Role;
import com.nhnacademy.member_server.entity.Status;
import com.nhnacademy.member_server.global.jwt.JwtUtil;
import com.nhnacademy.member_server.repository.GradeRepository;
import com.nhnacademy.member_server.repository.MemberRepository;
import com.nhnacademy.member_server.security.UserDetailsImpl;
import com.nhnacademy.member_server.service.impl.AuthServiceImpl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private GradeRepository gradeRepository;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "refreshExpirationTime", 604800000L); // 7 days
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    @DisplayName("로그인 성공 - 토큰 발급 및 Redis 저장")
    void loginUser_Success() {
        // given
        String loginId = "testUser";
        String password = "password123";
        Long memberId = 1L;
        Role role = Role.USER;

        Member member = Member.builder()
                .id(memberId)
                .loginId(loginId)
                .password("encodedPassword")
                .role(role)
                .status(Status.ACTIVE)
                .build();

        UserDetailsImpl userDetails = new UserDetailsImpl(member);
        Authentication authentication = new UsernamePasswordAuthenticationToken(userDetails, null);

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(authentication);
        when(jwtUtil.createAccessToken(memberId, role, loginId)).thenReturn("access-token");
        when(jwtUtil.createRefreshToken(memberId)).thenReturn("refresh-token");

        // when
        TokenDto tokenDto = authService.loginUser(loginId, password);

        // then
        assertThat(tokenDto.getAccessToken()).isEqualTo("access-token");
        assertThat(tokenDto.getRefreshToken()).isEqualTo("refresh-token");
        verify(valueOperations).set(eq("RT:" + memberId), eq("refresh-token"), eq(604800000L), eq(TimeUnit.MILLISECONDS));
        assertThat(member.getLastLoginAt()).isNotNull();
    }

    @Test
    @DisplayName("회원가입 성공 - USER 역할 기본값")
    void signup_Success_DefaultUserRole() {
        // given
        MemberCreateRequest request = new MemberCreateRequest(
                "newUser",
                "password123",
                "홍길동",
                "010-1234-5678",
                "test@test.com",
                Gender.MALE,
                LocalDate.of(1990, 1, 1),
                null // role is null, should default to USER
        );

        Grade basicGrade = new Grade();
        basicGrade.setId(1L);
        basicGrade.setGradeName("GENERAL");
        basicGrade.setPointRate(BigDecimal.valueOf(0.05));

        when(memberRepository.existsByLoginId("newUser")).thenReturn(false);
        when(gradeRepository.findByGradeName("GENERAL")).thenReturn(Optional.of(basicGrade));
        when(passwordEncoder.encode("password123")).thenReturn("encodedPassword");

        // when
        authService.signup(request);

        // then
        verify(memberRepository).save(any(Member.class));
    }

    @Test
    @DisplayName("회원가입 성공 - ADMIN 역할 지정")
    void signup_Success_AdminRole() {
        // given
        MemberCreateRequest request = new MemberCreateRequest(
                "adminUser",
                "adminPass",
                "관리자",
                "010-9999-9999",
                "admin@test.com",
                Gender.FEMALE,
                LocalDate.of(1985, 5, 15),
                Role.ADMIN
        );

        Grade basicGrade = new Grade();
        basicGrade.setGradeName("GENERAL");

        when(memberRepository.existsByLoginId("adminUser")).thenReturn(false);
        when(gradeRepository.findByGradeName("GENERAL")).thenReturn(Optional.of(basicGrade));
        when(passwordEncoder.encode("adminPass")).thenReturn("encodedAdminPass");

        // when
        authService.signup(request);

        // then
        verify(memberRepository).save(any(Member.class));
    }

    @Test
    @DisplayName("회원가입 실패 - 중복된 로그인 ID")
    void signup_Fail_DuplicateLoginId() {
        // given
        MemberCreateRequest request = new MemberCreateRequest(
                "existingUser",
                "password",
                "김철수",
                "010-1111-2222",
                "existing@test.com",
                Gender.MALE,
                LocalDate.of(1995, 3, 10),
                Role.USER
        );

        when(memberRepository.existsByLoginId("existingUser")).thenReturn(true);

        // when & then
        assertThatThrownBy(() -> authService.signup(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("이미 존재하는 아이디입니다.");
    }

    @Test
    @DisplayName("회원가입 실패 - 기본 등급이 DB에 없음")
    void signup_Fail_NoBasicGrade() {
        // given
        MemberCreateRequest request = new MemberCreateRequest(
                "newUser",
                "password",
                "박영희",
                "010-3333-4444",
                "test@test.com",
                Gender.FEMALE,
                LocalDate.of(2000, 7, 20),
                Role.USER
        );

        when(memberRepository.existsByLoginId("newUser")).thenReturn(false);
        when(gradeRepository.findByGradeName("GENERAL")).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> authService.signup(request))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("기본 등급이 DB에 없습니다.");
    }

    @Test
    @DisplayName("토큰 재발급 성공")
    void reissue_Success() {
        // given
        String refreshToken = "valid-refresh-token";
        Long memberId = 1L;

        Member member = Member.builder()
                .id(memberId)
                .loginId("testUser")
                .role(Role.USER)
                .status(Status.ACTIVE)
                .build();

        when(jwtUtil.validateToken(refreshToken)).thenReturn(true);
        when(jwtUtil.getUserId(refreshToken)).thenReturn(memberId);
        when(valueOperations.get("RT:" + memberId)).thenReturn(refreshToken);
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(jwtUtil.createAccessToken(memberId, Role.USER, "testUser")).thenReturn("new-access-token");
        when(jwtUtil.createRefreshToken(memberId)).thenReturn("new-refresh-token");

        // when
        TokenDto tokenDto = authService.reissue(refreshToken);

        // then
        assertThat(tokenDto.getAccessToken()).isEqualTo("new-access-token");
        assertThat(tokenDto.getRefreshToken()).isEqualTo("new-refresh-token");
        verify(valueOperations).set(eq("RT:" + memberId), eq("new-refresh-token"), eq(604800000L), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("토큰 재발급 실패 - 유효하지 않은 토큰")
    void reissue_Fail_InvalidToken() {
        // given
        String invalidToken = "invalid-token";

        when(jwtUtil.validateToken(invalidToken)).thenReturn(false);

        // when & then
        assertThatThrownBy(() -> authService.reissue(invalidToken))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("유효하지 않은 Refresh Token입니다.");
    }

    @Test
    @DisplayName("토큰 재발급 실패 - Redis에 토큰 없음")
    void reissue_Fail_TokenNotInRedis() {
        // given
        String refreshToken = "valid-token";
        Long memberId = 1L;

        when(jwtUtil.validateToken(refreshToken)).thenReturn(true);
        when(jwtUtil.getUserId(refreshToken)).thenReturn(memberId);
        when(valueOperations.get("RT:" + memberId)).thenReturn(null);

        // when & then
        assertThatThrownBy(() -> authService.reissue(refreshToken))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("토큰이 만료되었거나 일치하지 않습니다.");
    }

    @Test
    @DisplayName("토큰 재발급 실패 - Redis 토큰과 불일치")
    void reissue_Fail_TokenMismatch() {
        // given
        String refreshToken = "valid-token";
        Long memberId = 1L;

        when(jwtUtil.validateToken(refreshToken)).thenReturn(true);
        when(jwtUtil.getUserId(refreshToken)).thenReturn(memberId);
        when(valueOperations.get("RT:" + memberId)).thenReturn("different-token");

        // when & then
        assertThatThrownBy(() -> authService.reissue(refreshToken))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("토큰이 만료되었거나 일치하지 않습니다.");
    }

    @Test
    @DisplayName("토큰 재발급 실패 - 탈퇴한 회원")
    void reissue_Fail_WithdrawnMember() {
        // given
        String refreshToken = "valid-token";
        Long memberId = 1L;

        Member withdrawnMember = Member.builder()
                .id(memberId)
                .status(Status.WITHDRAWAL)
                .build();

        when(jwtUtil.validateToken(refreshToken)).thenReturn(true);
        when(jwtUtil.getUserId(refreshToken)).thenReturn(memberId);
        when(valueOperations.get("RT:" + memberId)).thenReturn(refreshToken);
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(withdrawnMember));

        // when & then
        assertThatThrownBy(() -> authService.reissue(refreshToken))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("탈퇴된 회원입니다.");
    }

    @Test
    @DisplayName("로그아웃 성공 - Redis에서 토큰 삭제 및 블랙리스트 추가")
    void logout_Success() {
        // given
        String accessToken = "access-token";
        Long memberId = 1L;
        long remainingTime = 3600000L; // 1 hour

        when(jwtUtil.getRemainingTime(accessToken)).thenReturn(remainingTime);

        // when
        authService.logout(accessToken, memberId);

        // then
        verify(redisTemplate).delete("RT:" + memberId);
        verify(valueOperations).set(accessToken, "logout", remainingTime, TimeUnit.MILLISECONDS);
    }

    @Test
    @DisplayName("로그아웃 - 토큰 만료 시간이 0 이하면 블랙리스트에 추가하지 않음")
    void logout_ExpiredToken_NoBlacklist() {
        // given
        String accessToken = "expired-token";
        Long memberId = 1L;

        when(jwtUtil.getRemainingTime(accessToken)).thenReturn(0L);

        // when
        authService.logout(accessToken, memberId);

        // then
        verify(redisTemplate).delete("RT:" + memberId);
        verify(valueOperations, org.mockito.Mockito.never()).set(anyString(), anyString(), anyLong(), any(TimeUnit.class));
    }
}