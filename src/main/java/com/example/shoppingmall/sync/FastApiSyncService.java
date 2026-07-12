package com.example.shoppingmall.sync;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClient;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;

/**
 * FastAPI 상품 색인 동기화 클라이언트.
 *
 * FastAPI 계약(routers/admin.py — X-ADMIN-KEY 헤더 인증):
 *  - POST   /admin/products/reindex        body {"product_id": N} : 1건 재색인(upsert)
 *  - DELETE /admin/products/{product_id}                          : 1건 색인 제거
 *  - POST   /admin/products/reindex-all                           : 전체 재색인
 *
 * 장애 정책: 동기화 실패는 로그만 남기고 관리자 CRUD 는 성공 처리한다.
 * (색인 불일치는 관리자 화면의 '전체 재색인' 버튼으로 언제든 복구 가능 —
 *  상품 저장 실패보다 색인 지연이 훨씬 값싼 장애라는 팀 판단)
 * 타임아웃: 연결/응답 타임아웃을 짧게 걸어 FastAPI 다운 시 관리자 화면이
 * 무한 대기하지 않게 한다.
 */
@Slf4j
@Service
public class FastApiSyncService {

    @Value("${fastapi.base-url}")
    private String baseUrl;

    @Value("${fastapi.admin-key}")
    private String adminKey;

    @Value("${fastapi.connect-timeout-ms:3000}")
    private int connectTimeoutMs;

    @Value("${fastapi.read-timeout-ms:10000}")
    private int readTimeoutMs;

    private RestClient restClient;

    @PostConstruct
    void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("X-ADMIN-KEY", adminKey)
                .build();
    }

    /** 상품 등록/수정/삭제 커밋 완료 후 색인 동기화 (롤백 시 미실행). */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProductChanged(ProductSyncEvent event) {
        try {
            if (event.getType() == ProductSyncEvent.Type.UPSERT) {
                restClient.post()
                        .uri("/admin/products/reindex")
                        .body(Map.of("product_id", event.getProductId()))
                        .retrieve()
                        .toBodilessEntity();
                log.info("FastAPI 재색인 완료: product_id={}", event.getProductId());
            } else {
                restClient.delete()
                        .uri("/admin/products/{id}", event.getProductId())
                        .retrieve()
                        .toBodilessEntity();
                log.info("FastAPI 색인 삭제 완료: product_id={}", event.getProductId());
            }
        } catch (Exception e) {
            log.error("FastAPI 색인 동기화 실패(관리자 화면 '전체 재색인'으로 복구 가능): "
                    + "type={}, product_id={}, cause={}",
                    event.getType(), event.getProductId(), e.getMessage());
        }
    }

    /** 전체 재색인 프록시 — 관리자 화면 버튼에서 호출. 성공 여부 반환. */
    public boolean reindexAll() {
        try {
            restClient.post()
                    .uri("/admin/products/reindex-all")
                    .retrieve()
                    .toBodilessEntity();
            log.info("FastAPI 전체 재색인 요청 완료");
            return true;
        } catch (Exception e) {
            log.error("FastAPI 전체 재색인 실패: {}", e.getMessage());
            return false;
        }
    }
}
