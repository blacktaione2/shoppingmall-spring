package com.example.shoppingmall.product;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shoppingmall.sync.ProductSyncEvent;

import lombok.RequiredArgsConstructor;

/**
 * 상품 도메인 서비스.
 *
 * FastAPI 색인 동기화: 등록/수정/삭제가 커밋된 뒤에만 색인이 갱신되도록
 * 트랜잭션 안에서 ProductSyncEvent 를 발행하고, 실제 HTTP 호출은
 * FastApiSyncService 의 @TransactionalEventListener(AFTER_COMMIT)가 수행한다.
 * (롤백된 변경이 색인에 반영되는 사고 방지 — 팀 확정 패턴)
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 사용자 목록: 판매중(ACTIVE) 상품 + 검색/필터. 상품 수십 건 규모라 메모리 필터로 충분.
     *
     * [정리] hideSoldOut 파라미터 제거 — findByStatusOrderByCreatedAtDesc("ACTIVE") 가
     * 이미 SOLD_OUT 상품을 전부 걸러내므로, 별도 "품절 상품 숨기기" 옵션은 켜져있으나
     * 항상 무의미했고(라벨과 실제 동작 불일치로 혼란만 유발) 삭제하기로 결정.
     * [버그 수정] lowStockOnly 임계값을 5 → 9 로 변경. 화면 "재고 임박" 배지(상세/목록
     * 공통)는 항상 stock<=9 기준인데 필터만 stock<=5 를 써서, 배지가 떠 있는 상품이
     * 필터를 켜면 사라지는 불일치가 있었다.
     */
    public List<Product> search(String category, String keyword, boolean lowStockOnly) {
        List<Product> list = productRepository.findByStatusOrderByCreatedAtDesc("ACTIVE");
        List<Product> result = new ArrayList<>();
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();

        for (Product p : list) {
            if (category != null && !category.isEmpty()
                    && !category.equals(p.getCategory())) continue;
            if (!kw.isEmpty()) {
                String name = p.getName() == null ? "" : p.getName().toLowerCase();
                String desc = p.getDescription() == null ? "" : p.getDescription().toLowerCase();
                if (!name.contains(kw) && !desc.contains(kw)) continue;
            }
            int stock = p.getStockQuantity() == null ? 0 : p.getStockQuantity();
            if (lowStockOnly && (stock <= 0 || stock > 9)) continue;   // 재고 1~9개(화면 배지와 동일 기준)
            result.add(p);
        }
        return result;
    }

    /**
     * 상세 페이지 "같은 카테고리 추천" 캐러셀용 — ACTIVE + 같은 카테고리 + 현재 상품 제외,
     * 최신 등록순 최대 limit개. (search()와 동일하게 상품 수십 건 규모라 메모리 필터로 충분)
     */
    public List<Product> relatedProducts(String category, Long excludeId, int limit) {
        if (category == null || category.isEmpty()) return Collections.emptyList();
        List<Product> list = productRepository.findByStatusOrderByCreatedAtDesc("ACTIVE");
        List<Product> result = new ArrayList<>();
        for (Product p : list) {
            if (!category.equals(p.getCategory())) continue;
            if (excludeId != null && excludeId.equals(p.getProductId())) continue;
            result.add(p);
            if (result.size() >= limit) break;
        }
        return result;
    }

    /** 메인 마퀴용 랜덤 상품 (판매중만, 최대 limit개). */
    public List<Product> randomProducts(int limit) {
        List<Product> list = new ArrayList<>(
                productRepository.findByStatusOrderByCreatedAtDesc("ACTIVE"));
        Collections.shuffle(list);
        return list.size() > limit ? list.subList(0, limit) : list;
    }

    /** 관리자 목록: 상태 무관 전체. */
    public List<Product> findAllForAdmin() {
        return productRepository.findAllByOrderByProductIdDesc();
    }

    public Product findById(Long id) {
        return productRepository.findById(id).orElse(null);
    }

    @Transactional
    public Product save(Product product) {
        if (product.getCreatedAt() == null) product.setCreatedAt(LocalDateTime.now());
        if (product.getStatus() == null || product.getStatus().isEmpty()) {
            product.setStatus("ACTIVE");
        }
        Product saved = productRepository.save(product);
        eventPublisher.publishEvent(ProductSyncEvent.upsert(saved.getProductId()));
        return saved;
    }

    @Transactional
    public Product update(Product form) {
        Product product = productRepository.findById(form.getProductId()).orElse(null);
        if (product == null) return null;
        product.setName(form.getName());
        product.setPrice(form.getPrice());
        product.setStockQuantity(form.getStockQuantity());
        product.setDescription(form.getDescription());
        product.setCategory(form.getCategory());
        product.setImageUrl(form.getImageUrl());
        product.setManufacturer(form.getManufacturer());
        if (form.getStatus() != null && !form.getStatus().isEmpty()) {
            product.setStatus(form.getStatus());
        }
        eventPublisher.publishEvent(ProductSyncEvent.upsert(product.getProductId()));
        return product;
    }

    @Transactional
    public void delete(Long id) {
        productRepository.deleteById(id);
        eventPublisher.publishEvent(ProductSyncEvent.delete(id));
    }
}
