package com.example.shoppingmall.order;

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
 * ORDERS 테이블 엔티티 — schema.sql 정합.
 *
 * ⚠️ ORDER_STATUS 는 반드시 영문 enum 값으로 저장할 것 (DB CHECK 제약 +
 * FastAPI 주문조회가 영문 → 한글 라벨 매핑을 전제로 동작):
 *   PENDING(결제대기) / PAID(결제완료) / SHIPPED(배송중) /
 *   DELIVERED(배송완료) / CANCELLED / REFUNDED
 * 한글을 직접 저장하면 챗봇 주문조회의 상태 표시가 깨진다.
 */
@Entity
@Data
@Table(name = "ORDERS")
public class Orders {

    /** ORDER_STATUS 허용값 (FastAPI database/oracle_db.py 매핑과 정합) */
    public static final String STATUS_PENDING   = "PENDING";
    public static final String STATUS_PAID      = "PAID";
    public static final String STATUS_SHIPPED   = "SHIPPED";
    public static final String STATUS_DELIVERED = "DELIVERED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_REFUNDED  = "REFUNDED";

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "ORDER_SEQ_GEN")
    @SequenceGenerator(name = "ORDER_SEQ_GEN", sequenceName = "ORDER_SEQ",
                       allocationSize = 1)
    @Column(name = "ORDER_ID")
    private Long orderId;

    @Column(name = "MEMBER_ID")
    private Long memberId;

    @Column(name = "TOTAL_PRICE")
    private Long totalPrice;

    @Column(name = "ORDER_STATUS")
    private String orderStatus = STATUS_PENDING;

    @Column(name = "ORDER_DATE")
    private LocalDateTime orderDate;

    /** 화면 표시용 한글 라벨 — FastAPI(_ORDER_STATUS_KO)와 동일 문구로 통일 */
    public String getStatusLabel() {
        if (orderStatus == null) return "";
        switch (orderStatus) {
            case STATUS_PENDING:   return "결제대기";
            case STATUS_PAID:      return "결제완료";
            case "PREPARING":      return "배송준비중";
            case STATUS_SHIPPED:   return "배송중";
            case STATUS_DELIVERED: return "배송완료";
            case STATUS_CANCELLED: return "주문취소";
            case STATUS_REFUNDED:  return "환불완료";
            default:               return orderStatus;
        }
    }
}
