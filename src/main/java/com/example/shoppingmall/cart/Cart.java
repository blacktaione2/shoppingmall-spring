package com.example.shoppingmall.cart;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

/**
 * CART 테이블 엔티티 — schema.sql 정합 (ID: IDENTITY).
 *
 * [담당 팀원 코드 수령 전 스캐폴드]
 * DB 계약(컬럼·타입)을 먼저 고정해 두는 목적. 비즈니스 로직은 CartController
 * 스텁과 함께 팀원 코드 수령 시 이 계약 위에 얹는다.
 */
@Entity
@Data
@Table(name = "CART")
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ID")
    private Long id;

    @Column(name = "MEMBER_ID")
    private Long memberId;

    @Column(name = "PRODUCT_ID")
    private Long productId;

    @Column(name = "QUANTITY")
    private Integer quantity;

    @Column(name = "CREATED_AT")
    private LocalDateTime createdAt;
}
