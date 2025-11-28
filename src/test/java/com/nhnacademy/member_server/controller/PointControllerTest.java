package com.nhnacademy.member_server.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nhnacademy.member_server.dto.response.PointBalanceResponse;
import java.util.Collections;
import com.nhnacademy.member_server.dto.response.PointHistoryResponse;
import com.nhnacademy.member_server.service.impl.PointServiceImpl;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("local")
class PointControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PointServiceImpl pointService;

    @Test
    @DisplayName("포인트 잔액 조회 성공")
    void getMyBalance_Success() throws Exception {
        // given
        Long memberId = 1L;
        PointBalanceResponse response = new PointBalanceResponse(memberId, 50000L);

        when(pointService.getBalance(memberId)).thenReturn(response);

        // when & then
        mockMvc.perform(get("/api/points/balance")
                        .header("X-USER-ID", memberId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(1))
                .andExpect(jsonPath("$.currentPoint").value(50000));
    }

    @Test
    @DisplayName("포인트 이력 조회 성공 - 기본 페이징")
    void getMyHistory_Success_DefaultPaging() throws Exception {
        // given
        Long memberId = 1L;
        PointHistoryResponse history1 = new PointHistoryResponse(
                1L, 1000L, "구매 적립", 51000L, LocalDateTime.now(), 100L
        );
        PointHistoryResponse history2 = new PointHistoryResponse(
                2L, -500L, "포인트 사용", 50500L, LocalDateTime.now(), 101L
        );

        Page<PointHistoryResponse> page = new PageImpl<>(Arrays.asList(history1, history2));

        when(pointService.getHistory(eq(memberId), any(Pageable.class))).thenReturn(page);

        // when & then
        mockMvc.perform(get("/api/points/history")
                        .header("X-USER-ID", memberId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(2));
    }

    @Test
    @DisplayName("포인트 이력 조회 성공 - 커스텀 페이징")
    void getMyHistory_Success_CustomPaging() throws Exception {
        // given
        Long memberId = 2L;
        Page<PointHistoryResponse> page = new PageImpl<>(Collections.emptyList());

        when(pointService.getHistory(eq(memberId), any(Pageable.class))).thenReturn(page);

        // when & then
        mockMvc.perform(get("/api/points/history")
                        .header("X-USER-ID", memberId)
                        .param("page", "1")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }
}