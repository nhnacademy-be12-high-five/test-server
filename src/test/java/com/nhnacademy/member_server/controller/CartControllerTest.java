package com.nhnacademy.member_server.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nhnacademy.member_server.dto.CartAddRequest;
import com.nhnacademy.member_server.dto.CartDetailResponse;
import com.nhnacademy.member_server.dto.CartListResponse;
import com.nhnacademy.member_server.service.impl.CartServiceImpl;
import jakarta.servlet.http.Cookie;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@ActiveProfiles("local")
class CartControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartServiceImpl cartService;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("장바구니에 책 추가 - 비회원, 새 쿠키 생성")
    @WithAnonymousUser
    void addBook_Guest_NewCookie() throws Exception {
        // given
        CartAddRequest request = new CartAddRequest(1L, 2);
        String newCartId = "123";

        when(cartService.addBookToCart(any(CartAddRequest.class), isNull(), isNull()))
                .thenReturn(newCartId);

        // when & then
        mockMvc.perform(post("/api/cart/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(cookie().value("guestCookie", newCartId))
                .andExpect(cookie().maxAge("guestCookie", 60 * 60 * 24 * 30));

        verify(cartService).addBookToCart(any(CartAddRequest.class), isNull(), isNull());
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 비회원, 기존 쿠키 사용")
    @WithAnonymousUser
    void addBook_Guest_ExistingCookie() throws Exception {
        // given
        CartAddRequest request = new CartAddRequest(2L, 1);
        String existingCartId = "456";

        when(cartService.addBookToCart(any(CartAddRequest.class), isNull(), eq(existingCartId)))
                .thenReturn(null); // 기존 카트 사용

        // when & then
        mockMvc.perform(post("/api/cart/items")
                        .cookie(new Cookie("guestCookie", existingCartId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated());

        verify(cartService).addBookToCart(any(CartAddRequest.class), isNull(), eq(existingCartId));
    }

    @Test
    @DisplayName("장바구니 조회 - 비회원, 빈 장바구니")
    @WithAnonymousUser
    void getCartItems_Guest_EmptyCart() throws Exception {
        // given
        CartListResponse emptyResponse = new CartListResponse(Collections.emptyList(), 0L);

        when(cartService.getCartItemList(isNull(), isNull())).thenReturn(emptyResponse);

        // when & then
        mockMvc.perform(get("/api/cart"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartDetailResponses").isEmpty())
                .andExpect(jsonPath("$.totalCartPrice").value(0));
    }

    @Test
    @DisplayName("장바구니 조회 - 비회원, 아이템 있음")
    @WithAnonymousUser
    void getCartItems_Guest_WithItems() throws Exception {
        // given
        String guestId = "789";
        CartDetailResponse item1 = new CartDetailResponse(1L, "Book 1", "Author 1", 10000L, 2, 20000L, "img1.jpg");
        CartDetailResponse item2 = new CartDetailResponse(2L, "Book 2", "Author 2", 15000L, 1, 15000L, "img2.jpg");
        CartListResponse response = new CartListResponse(Arrays.asList(item1, item2), 35000L);

        when(cartService.getCartItemList(isNull(), eq(guestId))).thenReturn(response);

        // when & then
        mockMvc.perform(get("/api/cart")
                        .cookie(new Cookie("guestCookie", guestId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartDetailResponses").isArray())
                .andExpect(jsonPath("$.cartDetailResponses.length()").value(2))
                .andExpect(jsonPath("$.totalCartPrice").value(35000));
    }

    @Test
    @DisplayName("장바구니 아이템 삭제 - 비회원")
    @WithAnonymousUser
    void removeCartItem_Guest() throws Exception {
        // given
        String guestId = "999";

        // when & then
        mockMvc.perform(post("/api/cart")
                        .cookie(new Cookie("guestCookie", guestId)))
                .andExpect(status().isNoContent());

        verify(cartService).deleteCartItem(isNull(), eq(guestId));
    }
}