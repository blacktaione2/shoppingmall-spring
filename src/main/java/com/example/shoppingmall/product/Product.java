package com.example.shoppingmall.product;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.Data;

/**
 * PRODUCT 테이블 엔티티 — schema.sql 정합.
 *
 * 컬럼-필드 매핑 주의점(팀 합의 사항):
 *  - PRODUCT_NAME → name          : 화면(${product.name})/폼(name="name") 계약과 일치
 *  - STOCK        → stockQuantity : Java 필드명이 컬럼명과 다름(화면 계약 ${product.stockQuantity})
 *  - IMAGE_URL    : PHASE 2 CLIP 색인 + 카드 썸네일 겸용, VARCHAR2(1000)
 *  - STATUS       : 'ACTIVE' / 'INACTIVE' — 목록 노출 여부(소프트 삭제 대용)
 */
@Entity
@Data
@Table(name = "PRODUCT")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "PRODUCT_SEQ_GEN")
    @SequenceGenerator(name = "PRODUCT_SEQ_GEN", sequenceName = "PRODUCT_SEQ",
                       allocationSize = 1)
    @Column(name = "PRODUCT_ID")
    private Long productId;

    @Column(name = "PRODUCT_NAME")
    private String name;

    @Column(name = "PRICE")
    private Long price;

    @Column(name = "STOCK")
    private Integer stockQuantity;

    @Column(name = "DESCRIPTION")
    private String description;

    @Column(name = "CATEGORY")
    private String category;          // '상의'·'하의'·'신발'·'아우터'·'전자기기'·'뷰티'

    @Column(name = "CREATED_AT")
    private LocalDateTime createdAt;

    @Column(name = "IMAGE_URL")
    private String imageUrl;

    @Column(name = "MANUFACTURER")
    private String manufacturer;

    @Column(name = "STATUS")
    private String status;            // 'ACTIVE' / 'INACTIVE'
}
