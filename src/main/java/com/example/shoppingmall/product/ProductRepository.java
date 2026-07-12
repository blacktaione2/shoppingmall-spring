package com.example.shoppingmall.product;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByStatusOrderByCreatedAtDesc(String status);

    List<Product> findAllByOrderByProductIdDesc();

    /**
     * 주문 확정 전용 조회 — 행 잠금(SELECT ... FOR UPDATE).
     *
     * [동시성] 재고 검증→차감이 잠금 없이 이뤄지면 마지막 1개에 동시 주문 2건이
     * 모두 통과하는 초과판매(TOCTOU)가 생긴다. 주문 트랜잭션이 커밋될 때까지
     * 해당 상품 행을 잠가 검증-차감을 직렬화한다. 조회/목록 경로는 기존
     * findById 를 그대로 써서 읽기 성능에 영향이 없다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.productId = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
}
