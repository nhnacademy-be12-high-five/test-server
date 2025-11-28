package com.nhnacademy.member_server.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nhnacademy.member_server.dto.request.PointEarnRequest;
import com.nhnacademy.member_server.dto.request.PointTransactionRequest;
import com.nhnacademy.member_server.entity.PointEventType;
import com.nhnacademy.member_server.service.impl.PointServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("local")
class PointInternalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PointServiceImpl pointService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("포인트 적립 - 주문 적립")
    void earnPoint_OrderEarn_Success() throws Exception {
        // given
        PointEarnRequest request = new PointEarnRequest(1L, 1L, 10000L, PointEventType.ORDER);

        when(pointService.earnPoint(any(PointEarnRequest.class))).thenReturn(55000L);

        // when & then
        mockMvc.perform(post("/internal/points/earn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(1))
                .andExpect(jsonPath("$.remainingBalance").value(55000));
    }

    @Test
    @DisplayName("포인트 적립 - 리뷰 적립")
    void earnPoint_ReviewEarn_Success() throws Exception {
        // given
        PointEarnRequest request = new PointEarnRequest(2L, null, null, PointEventType.REVIEW);

        when(pointService.earnPoint(any(PointEarnRequest.class))).thenReturn(50200L);

        // when & then
        mockMvc.perform(post("/internal/points/earn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(2))
                .andExpect(jsonPath("$.remainingBalance").value(50200));
    }

    @Test
    @DisplayName("포인트 사용 성공")
    void usePoint_Success() throws Exception {
        // given
        PointTransactionRequest request = new PointTransactionRequest(1L, 3000L, 100L);

        when(pointService.usePoint(any(PointTransactionRequest.class))).thenReturn(47000L);

        // when & then
        mockMvc.perform(post("/internal/points/use")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(1))
                .andExpect(jsonPath("$.remainingBalance").value(47000));
    }

    @Test
    @DisplayName("포인트 환불 성공")
    void revertPoint_Success() throws Exception {
        // given
        PointTransactionRequest request = new PointTransactionRequest(1L, 2000L, 101L);

        when(pointService.revertPoint(any(PointTransactionRequest.class))).thenReturn(52000L);

        // when & then
        mockMvc.perform(post("/internal/points/revert")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(1))
                .andExpect(jsonPath("$.remainingBalance").value(52000));
    }
}