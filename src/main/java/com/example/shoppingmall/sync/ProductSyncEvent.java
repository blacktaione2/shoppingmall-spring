package com.example.shoppingmall.sync;

import lombok.Getter;

/**
 * 상품 변경 → FastAPI 색인 동기화 이벤트.
 *
 * 트랜잭션 커밋 이후(AFTER_COMMIT)에만 처리되도록 이벤트로 분리한다.
 * 커밋 전에 HTTP 를 쏘면 롤백된 변경이 색인에 남는 정합성 사고가 나기 때문.
 */
@Getter
public class ProductSyncEvent {

    public enum Type { UPSERT, DELETE }

    private final Type type;
    private final Long productId;

    private ProductSyncEvent(Type type, Long productId) {
        this.type = type;
        this.productId = productId;
    }

    public static ProductSyncEvent upsert(Long productId) {
        return new ProductSyncEvent(Type.UPSERT, productId);
    }

    public static ProductSyncEvent delete(Long productId) {
        return new ProductSyncEvent(Type.DELETE, productId);
    }
}
