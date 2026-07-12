package com.example.shoppingmall;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 쇼핑몰 통합 애플리케이션 (Spring Boot 3.4.1 / Java 21).
 *
 * 역할 분담(팀 아키텍처):
 *  - Spring Boot(8080) : 페이지 렌더링(Thymeleaf) + 회원/상품/주문 도메인 + 세션 인증
 *  - FastAPI(8000)     : AI 챗봇 전담 — 브라우저 JS(chatbot.js)가 직접 호출(CORS)
 *  - 연동 접점 3곳     : ① CHAT_TOKEN 브릿지(로그인 시 발급 → meta 태그로 노출)
 *                        ② 상품 색인 동기화(FastApiSyncService → /admin/products/*)
 *                        ③ 공유 Oracle 스키마(schema.sql 단일 출처)
 */
@SpringBootApplication
public class ShoppingmallApplication {

    public static void main(String[] args) {
        SpringApplication.run(ShoppingmallApplication.class, args);
    }
}
