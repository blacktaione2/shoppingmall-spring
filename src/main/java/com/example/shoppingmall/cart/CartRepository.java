package com.example.shoppingmall.cart;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CartRepository extends JpaRepository<Cart, Long> {

    List<Cart> findByMemberIdOrderByCreatedAtDesc(Long memberId);

    Cart findByMemberIdAndProductId(Long memberId, Long productId);

    /** 장바구니 전체 주문 완료 후 비우기 (팀원 deleteByMember 로직의 Long FK 버전) */
    void deleteByMemberId(Long memberId);
}
