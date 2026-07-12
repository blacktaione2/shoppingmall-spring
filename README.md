# 쇼핑몰 통합 Spring Boot (AI 챗봇 연동)

팀원 파트(회원 관리 / 상품 화면)를 하나의 프로젝트로 통합하고,
FastAPI AI 백엔드와의 연동 접점을 완성한 버전입니다.
주문 + 장바구니 포함 3개 파트 통합 완료.

## 실행

```bash
# 로컬 (Wallet 경로를 본인 환경에 맞게)
./gradlew bootRun \
  -DDB_URL="jdbc:oracle:thin:@shoppingdb_medium?TNS_ADMIN=/path/to/wallet" \
  -DDB_USER=shopping_db_user -DDB_PASSWORD=... \
  -DFASTAPI_BASE_URL=http://localhost:8000 \
  -DFASTAPI_ADMIN_KEY=... \
  -DMAIL_USERNAME=... -DMAIL_PASSWORD=...
```

운영 배포 명령은 DEPLOY_CHECKLIST.md(FastAPI 저장소)의 인스턴스 1 절차와 동일합니다
(-D 시스템 프로퍼티 → application.properties 의 ${...} 플레이스홀더로 주입).

## FastAPI 연동 접점 (3곳)

| 접점 | Spring 측 | FastAPI 측 |
|---|---|---|
| ① CHAT_TOKEN 브릿지 | 로그인 시 UUID 발급 → CHAT_TOKEN MERGE(1일 만료) → `<meta name="chat-token">` | /chat/* 가 chat_token 으로 회원 식별 |
| ② 상품 색인 동기화 | FastApiSyncService (AFTER_COMMIT, X-ADMIN-KEY) | POST /admin/products/reindex, DELETE /admin/products/{id}, POST /admin/products/reindex-all |
| ③ 공유 Oracle 스키마 | JPA 엔티티 = schema.sql 정합 | oracledb 직접 조회(주문조회·개인화·이력) |

챗봇 위젯(chatbot.js)은 브라우저에서 FastAPI 를 직접 호출합니다
(`<meta name="fastapi-base-url">` ← `fastapi.base-url` 프로퍼티, CORS 는 FastAPI 측 설정).

## 주문 + 장바구니 (통합 완료)

팀원 코드(cart_order.zip) 수령 후 통합 완료. 비즈니스 로직(수량 합산, 재고 검증,
장바구니→주문 변환, 소유권 검증)은 팀원 원본을 따르고, 엔티티/URL/인증은 기존
계약(schema.sql 정합 Long FK 엔티티, 세션 loginMember, /cart/list·/order/direct)을
따랐다. 통합 시 교정/보강한 사항:

- 팀원 엔티티의 CART_SEQ/ORDER_ITEM_SEQ 시퀀스와 ORDER_ITEM.TOTAL_PRICE 컬럼은
  schema.sql 에 존재하지 않아(IDENTITY 방식) 기존 엔티티 유지, 로직만 이식
- 팀원 CartController 가 호출하던 increase/decrease/delete 는 서비스 구현이 없어
  (원본 미완성) 소유권 검증 의도를 살려 구현
- Principal 인증 → 세션 loginMember (전체 permitAll 구조 정합)
- redirect:/payment/{id} → 주문완료 페이지 (결제 화면 미존재)
- **재고 차감 보강**: 원본은 검증만 하고 차감이 없어 무한 주문 가능 + 챗봇 안내
  재고와 불일치 → 주문 확정 시 차감, 재고 0 도달 시 SOLD_OUT 전환 + FastAPI
  색인 동기화 이벤트 발행
- ORDER_STATUS 는 `Orders.STATUS_*` 영문 상수 사용 (FastAPI 한글 매핑 정합,
  화면 표시는 `getStatusLabel()` — FastAPI `_ORDER_STATUS_KO` 와 동일 문구)
- 뷰 4종(cart/list, orders/list, orders/detail, orders/complete)은 zip 에 없어
  기존 UI(fragments/style.css) 스타일로 신규 제작

## 통합 시 변경된 사항 (팀원 원본 대비)

0. Gradle wrapper: 9.5.1 → 8.11.1 (Boot 3.4.x 플러그인은 Gradle 8.x까지 지원)
1. build.gradle: Boot 4.1.0 + 존재하지 않는 테스트 아티팩트 → **3.4.1 + 표준 테스트 의존성**으로 교정(원본은 의존성 해석 실패로 빌드 불가)
2. 패키지: `com.example.member` → `com.example.shoppingmall.member` (클래스·메서드·변수명은 100% 유지)
3. MemberController: `/member/*` URL 별칭 추가 + 세션에 `loginMember`(SessionMember) 추가 저장 — 메인 헤더/회원 템플릿 양쪽 계약 충족
4. 메일 계정·관리자 초기 비밀번호: 평문 하드코딩 → 환경변수 주입(기본값 유지)
5. 관리자 경로(/admin/**, /product/save 등): 세션 ROLE 기반 AdminInterceptor 로 보호
