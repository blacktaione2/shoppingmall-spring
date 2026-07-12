package com.example.shoppingmall.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

/**
 * ORDER_ITEM 테이블 엔티티 — schema.sql 정합 (ID: IDENTITY).
 *
 * ⚠️ 수량 컬럼은 QUANTITY (PHASE 2 에서 예약어 "COUNT" 를 리네임 완료).
 *    PRICE 는 '주문 시점 단가' 스냅샷 — 상품 가격이 나중에 바뀌어도 주문 금액 불변.
 *    PRODUCT_NAME 도 동일한 원리의 스냅샷 — 상품이 나중에 삭제돼도 주문 내역의
 *    상품명은 그대로 남는다(scripts/migration_phase3.sql 참고).
 */
@Entity
@Data
@Table(name = "ORDER_ITEM")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    @Column(name = "ORDER_ID")
    private Long orderId;

    @Column(name = "PRODUCT_ID")
    private Long productId;

    @Column(name = "QUANTITY")
    private Integer quantity;

    @Column(name = "PRICE")
    private Long price;

    @Column(name = "PRODUCT_NAME")
    private String productName;
}
