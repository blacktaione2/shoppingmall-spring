package com.example.shoppingmall.cart;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shoppingmall.member.entity.Member;
import com.example.shoppingmall.member.repository.MemberRepository;
import com.example.shoppingmall.product.Product;
import com.example.shoppingmall.product.ProductRepository;

import lombok.RequiredArgsConstructor;

/**
 * 장바구니 서비스 — 팀원(주문/장바구니 담당) CartService 로직 이식.
 *
 * [통합 시 변경 사항 — 기존 코드 우선 원칙]
 *  · 엔티티: 팀원 버전(@ManyToOne + CART_SEQ)이 schema.sql(ID IDENTITY, 시퀀스 없음)과
 *    불일치해 기존 Long FK 엔티티를 유지하고, 비즈니스 로직만 이식했다.
 *  · findByLoginId: 기존 시그니처(Member 직접 반환, null 가능)에 맞춰
 *    Optional.orElseThrow 대신 null 체크로 변환.
 *  · 팀원 컨트롤러가 호출하던 increase/decrease/delete 는 서비스에 구현이 없어
 *    (원본 미완성) 소유권 검증 의도를 살려 여기서 구현했다.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    private final CartRepository cartRepository;
    private final MemberRepository memberRepository;
    private final ProductRepository productRepository;

    /** 장바구니 항목 + 상품을 함께 담는 화면용 행 (Long FK 라 JOIN FETCH 대신 조합) */
    public record CartRow(Cart cart, Product product, long lineTotal) {}

    private Member requireMember(String loginId) {
        Member member = memberRepository.findByLoginId(loginId);
        if (member == null) {
            throw new IllegalArgumentException("회원 정보를 찾을 수 없습니다.");
        }
        return member;
    }

    /** 담기: 동일 상품이 이미 있으면 수량 합산 (팀원 로직 유지) */
    public void addCart(String loginId, Long productId, Integer quantity) {
        Member member = requireMember(loginId);

        Product product = productRepository.findById(productId).orElse(null);
        if (product == null) {
            throw new IllegalArgumentException("상품 정보를 찾을 수 없습니다.");
        }

        int addQty = (quantity == null || quantity < 1) ? 1 : quantity;

        Cart cart = cartRepository.findByMemberIdAndProductId(
                member.getMemberId(), productId);

        if (cart == null) {
            cart = new Cart();
            cart.setMemberId(member.getMemberId());
            cart.setProductId(productId);
            cart.setQuantity(addQty);
            cart.setCreatedAt(LocalDateTime.now());
        } else {
            cart.setQuantity(cart.getQuantity() + addQty);
        }

        cartRepository.save(cart);
    }

    /** 내 장바구니 목록 — 상품 정보/합계까지 화면 계약(CartRow)으로 구성 */
    @Transactional(readOnly = true)
    public List<CartRow> getCartList(String loginId) {
        Member member = requireMember(loginId);

        List<Cart> carts = cartRepository.findByMemberIdOrderByCreatedAtDesc(
                member.getMemberId());

        List<CartRow> rows = new ArrayList<>();
        for (Cart cart : carts) {
            Product product = productRepository.findById(cart.getProductId()).orElse(null);
            if (product == null) {
                continue;   // 상품이 삭제된 항목은 화면에서 제외 (조용한 방어)
            }
            long price = product.getPrice() == null ? 0L : product.getPrice();
            rows.add(new CartRow(cart, product, price * cart.getQuantity()));
        }
        return rows;
    }

    /** 소유권 검증 — 본인 장바구니 항목만 조작 가능 (팀원 (cartId, loginId) 시그니처 의도) */
    private Cart requireOwnedCart(Long cartId, String loginId) {
        Member member = requireMember(loginId);
        Cart cart = cartRepository.findById(cartId).orElse(null);
        if (cart == null || !cart.getMemberId().equals(member.getMemberId())) {
            throw new IllegalArgumentException("장바구니 상품을 찾을 수 없습니다.");
        }
        return cart;
    }

    /** 수량 +1 (재고 상한 초과 방지) */
    public void increase(Long cartId, String loginId) {
        Cart cart = requireOwnedCart(cartId, loginId);
        Product product = productRepository.findById(cart.getProductId()).orElse(null);
        int stock = (product == null || product.getStockQuantity() == null)
                ? Integer.MAX_VALUE : product.getStockQuantity();
        if (cart.getQuantity() < stock) {
            cart.setQuantity(cart.getQuantity() + 1);
        }
    }

    /** 수량 -1 (1 미만 방지 — 팀원 updateQuantity 의 하한 로직 유지) */
    public void decrease(Long cartId, String loginId) {
        Cart cart = requireOwnedCart(cartId, loginId);
        if (cart.getQuantity() > 1) {
            cart.setQuantity(cart.getQuantity() - 1);
        }
    }

    /** 항목 삭제 (본인 것만) */
    public void delete(Long cartId, String loginId) {
        Cart cart = requireOwnedCart(cartId, loginId);
        cartRepository.delete(cart);
    }
}
