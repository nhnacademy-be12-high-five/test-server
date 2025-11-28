package com.nhnacademy.member_server.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nhnacademy.member_server.dto.CartAddRequest;
import com.nhnacademy.member_server.dto.CartDetailResponse;
import com.nhnacademy.member_server.dto.CartListResponse;
import com.nhnacademy.member_server.entity.Cart;
import com.nhnacademy.member_server.entity.CartItem;
import com.nhnacademy.member_server.entity.Member;
import com.nhnacademy.member_server.feign.BookFeignClient;
import com.nhnacademy.member_server.repository.CartItemRepository;
import com.nhnacademy.member_server.repository.CartRepository;
import com.nhnacademy.member_server.repository.MemberRepository;
import com.nhnacademy.member_server.service.impl.CartServiceImpl;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartServiceImplTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private BookFeignClient bookFeignClient;

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private CartServiceImpl cartService;

    @Test
    @DisplayName("장바구니 조회 - 카트가 없는 경우 빈 리스트 반환")
    void getCartItemList_NoCart_ReturnsEmptyList() {
        // given
        Long memberId = 1L;
        String guestId = null;

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.empty());

        // when
        CartListResponse response = cartService.getCartItemList(memberId, guestId);

        // then
        assertThat(response.cartDetailResponses()).isEmpty();
        assertThat(response.totalCartPrice()).isZero();
    }

    @Test
    @DisplayName("장바구니 조회 - 카트는 있지만 아이템이 없는 경우")
    void getCartItemList_EmptyCart_ReturnsEmptyList() {
        // given
        Long memberId = 1L;
        Cart cart = new Cart();
        cart.setId(10L);

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(10L)).thenReturn(Collections.emptyList());

        // when
        CartListResponse response = cartService.getCartItemList(memberId, null);

        // then
        assertThat(response.cartDetailResponses()).isEmpty();
        assertThat(response.totalCartPrice()).isZero();
    }

    @Test
    @DisplayName("장바구니 조회 성공 - 회원의 장바구니 아이템 조회")
    void getCartItemList_WithItems_Success() {
        // given
        Long memberId = 1L;
        Cart cart = new Cart();
        cart.setId(10L);

        CartItem item1 = new CartItem(1L, 2, cart);
        CartItem item2 = new CartItem(2L, 1, cart);
        List<CartItem> cartItems = Arrays.asList(item1, item2);

        CartDetailResponse book1 = new CartDetailResponse(1L, "Book 1", "Author 1", 10000L, 2, 20000L, "image1.jpg");
        CartDetailResponse book2 = new CartDetailResponse(2L, "Book 2", "Author 2", 15000L, 1, 15000L, "image2.jpg");

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(10L)).thenReturn(cartItems);
        when(bookFeignClient.getBooksBulk(anyList())).thenReturn(Arrays.asList(book1, book2));

        // when
        CartListResponse response = cartService.getCartItemList(memberId, null);

        // then
        assertThat(response.cartDetailResponses()).hasSize(2);
        assertThat(response.totalCartPrice()).isEqualTo(35000L);
    }

    @Test
    @DisplayName("장바구니 조회 성공 - 비회원 guestId로 조회")
    void getCartItemList_Guest_Success() {
        // given
        String guestId = "10";
        Cart cart = new Cart();
        cart.setId(10L);

        CartItem item = new CartItem(1L, 3, cart);
        CartDetailResponse book = new CartDetailResponse(1L, "Book", "Author", 5000L, 3, 15000L, "image.jpg");

        when(cartRepository.findGuestCartById(10L)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findAllByCartId(10L)).thenReturn(Collections.singletonList(item));
        when(bookFeignClient.getBooksBulk(anyList())).thenReturn(Collections.singletonList(book));

        // when
        CartListResponse response = cartService.getCartItemList(null, guestId);

        // then
        assertThat(response.cartDetailResponses()).hasSize(1);
        assertThat(response.totalCartPrice()).isEqualTo(15000L);
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 회원, 기존 카트 있음, 새 아이템")
    void addBookToCart_MemberWithExistingCart_NewItem_Success() {
        // given
        Long memberId = 1L;
        CartAddRequest request = new CartAddRequest(1L, 2);
        Cart cart = new Cart();
        cart.setId(10L);

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndBookId(10L, 1L)).thenReturn(Optional.empty());

        // when
        String result = cartService.addBookToCart(request, memberId, null);

        // then
        assertThat(result).isNull(); // 기존 회원 카트이므로 null 반환
        verify(cartItemRepository).save(any(CartItem.class));
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 회원, 기존 카트 있음, 기존 아이템 수량 증가")
    void addBookToCart_MemberWithExistingCart_ExistingItem_QuantityIncreased() {
        // given
        Long memberId = 1L;
        CartAddRequest request = new CartAddRequest(1L, 3);
        Cart cart = new Cart();
        cart.setId(10L);

        CartItem existingItem = new CartItem(1L, 2, cart);
        existingItem.setId(100L);

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.of(cart));
        when(cartItemRepository.findByCartIdAndBookId(10L, 1L)).thenReturn(Optional.of(existingItem));

        // when
        String result = cartService.addBookToCart(request, memberId, null);

        // then
        assertThat(result).isNull();
        assertThat(existingItem.getQuantity()).isEqualTo(5); // 2 + 3
        verify(cartItemRepository, never()).save(any(CartItem.class));
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 회원, 카트 없음, 새로 생성")
    void addBookToCart_MemberWithoutCart_CreatesNewCart() {
        // given
        Long memberId = 1L;
        CartAddRequest request = new CartAddRequest(1L, 1);
        Member member = new Member();
        member.setId(memberId);

        Cart newCart = new Cart(member);
        newCart.setId(20L);

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.empty());
        when(memberRepository.getReferenceById(memberId)).thenReturn(member);
        when(cartRepository.save(any(Cart.class))).thenReturn(newCart);
        when(cartItemRepository.findByCartIdAndBookId(20L, 1L)).thenReturn(Optional.empty());

        // when
        String result = cartService.addBookToCart(request, memberId, null);

        // then
        assertThat(result).isNull();
        verify(cartRepository).save(any(Cart.class));
        verify(cartItemRepository).save(any(CartItem.class));
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 비회원, 쿠키 없음, 새 카트 생성")
    void addBookToCart_GuestWithoutCookie_CreatesNewCart() {
        // given
        CartAddRequest request = new CartAddRequest(1L, 2);
        Cart newCart = new Cart(null);
        newCart.setId(30L);

        when(cartRepository.save(any(Cart.class))).thenReturn(newCart);
        when(cartItemRepository.findByCartIdAndBookId(30L, 1L)).thenReturn(Optional.empty());

        // when
        String result = cartService.addBookToCart(request, null, null);

        // then
        assertThat(result).isEqualTo("30"); // 새 카트 ID 반환
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 비회원, 기존 쿠키 있음, 기존 카트 사용")
    void addBookToCart_GuestWithCookie_UsesExistingCart() {
        // given
        String guestId = "40";
        CartAddRequest request = new CartAddRequest(1L, 1);
        Cart existingCart = new Cart(null);
        existingCart.setId(40L);

        when(cartRepository.findGuestCartById(40L)).thenReturn(Optional.of(existingCart));
        when(cartItemRepository.findByCartIdAndBookId(40L, 1L)).thenReturn(Optional.empty());

        // when
        String result = cartService.addBookToCart(request, null, guestId);

        // then
        assertThat(result).isNull(); // 기존 카트이므로 null
        verify(cartItemRepository).save(any(CartItem.class));
    }

    @Test
    @DisplayName("장바구니에 책 추가 - 비회원, 잘못된 쿠키, 새 카트 생성")
    void addBookToCart_GuestWithInvalidCookie_CreatesNewCart() {
        // given
        String invalidGuestId = "invalid";
        CartAddRequest request = new CartAddRequest(1L, 1);
        Cart newCart = new Cart(null);
        newCart.setId(50L);

        when(cartRepository.save(any(Cart.class))).thenReturn(newCart);
        when(cartItemRepository.findByCartIdAndBookId(50L, 1L)).thenReturn(Optional.empty());

        // when
        String result = cartService.addBookToCart(request, null, invalidGuestId);

        // then
        assertThat(result).isEqualTo("50");
        verify(cartRepository).save(any(Cart.class));
    }

    @Test
    @DisplayName("장바구니 아이템 삭제 - 회원 카트")
    void deleteCartItem_Member_Success() {
        // given
        Long memberId = 1L;
        Cart cart = new Cart();
        cart.setId(10L);

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.of(cart));

        // when
        cartService.deleteCartItem(memberId, null);

        // then
        verify(cartItemRepository).deleteByCartId(10L);
    }

    @Test
    @DisplayName("장바구니 아이템 삭제 - 비회원 카트")
    void deleteCartItem_Guest_Success() {
        // given
        String guestId = "20";
        Cart cart = new Cart();
        cart.setId(20L);

        when(cartRepository.findGuestCartById(20L)).thenReturn(Optional.of(cart));

        // when
        cartService.deleteCartItem(null, guestId);

        // then
        verify(cartItemRepository).deleteByCartId(20L);
    }

    @Test
    @DisplayName("장바구니 아이템 삭제 - 카트 없음, 아무 일도 일어나지 않음")
    void deleteCartItem_NoCart_DoesNothing() {
        // given
        Long memberId = 1L;

        when(cartRepository.findByMember_Id(memberId)).thenReturn(Optional.empty());

        // when
        cartService.deleteCartItem(memberId, null);

        // then
        verify(cartItemRepository, never()).deleteByCartId(anyLong());
    }
}