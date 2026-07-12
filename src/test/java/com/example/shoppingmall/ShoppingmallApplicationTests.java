package com.example.shoppingmall;

// 컨텍스트 로딩 스모크 테스트는 실제 DB(Wallet) 연결이 필요하므로
// CI/로컬에서 DB 없이도 통과하도록 단순 단위 테스트만 둔다.
// (통합 테스트는 팀 서버 환경에서 ./gradlew test -DDB_URL=... 로 수행)

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShoppingmallApplicationTests {

    @Test
    void orderStatusConstantsMatchFastApiContract() {
        // FastAPI(database/oracle_db.py) 한글 매핑 키와 정합 — 오타 회귀 방지
        assertEquals("PENDING",   com.example.shoppingmall.order.Orders.STATUS_PENDING);
        assertEquals("PAID",      com.example.shoppingmall.order.Orders.STATUS_PAID);
        assertEquals("SHIPPED",   com.example.shoppingmall.order.Orders.STATUS_SHIPPED);
        assertEquals("DELIVERED", com.example.shoppingmall.order.Orders.STATUS_DELIVERED);
        assertEquals("CANCELLED", com.example.shoppingmall.order.Orders.STATUS_CANCELLED);
        assertEquals("REFUNDED",  com.example.shoppingmall.order.Orders.STATUS_REFUNDED);
    }
}
