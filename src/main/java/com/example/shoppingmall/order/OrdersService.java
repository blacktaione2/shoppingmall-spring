package com.example.shoppingmall.order;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shoppingmall.cart.Cart;
import com.example.shoppingmall.cart.CartRepository;
import com.example.shoppingmall.member.entity.Member;
import com.example.shoppingmall.member.repository.MemberRepository;
import com.example.shoppingmall.product.Product;
import com.example.shoppingmall.product.ProductRepository;
import com.example.shoppingmall.sync.ProductSyncEvent;

import lombok.RequiredArgsConstructor;

/**
 * 주문 서비스 — 팀원(주문/장바구니 담당) OrdersService 로직 이식.
 *
 * [통합 시 변경 사항 — 기존 코드 우선 원칙]
 *  · 엔티티: 팀원 버전의 ORDER_ITEM_SEQ 시퀀스/ORDER_ITEM_ID·TOTAL_PRICE 컬럼이
 *    schema.sql(ID IDENTITY, TOTAL_PRICE 없음)과 불일치 → 기존 엔티티 유지, 로직만 이식.
 *  · ORDER_STATUS 는 Orders.STATUS_* 영문 상수 사용 — FastAPI 챗봇 주문조회의
 *    영문 enum → 한글 라벨 매핑과 정합(한글 직접 저장 금지).
 *
 * [팀원 원본에 없던 보강 — 데이터 정합성]
 *  · 재고 차감: 원본은 재고 '검증'만 하고 차감이 없어 무한 주문이 가능했고,
 *    FastAPI 챗봇이 안내하는 STOCK 과 실제가 어긋났다 → 주문 확정 시 차감.
 *  · SOLD_OUT 전환: 차감 후 재고 0 이면 STATUS='SOLD_OUT' (schema.sql 표준 조합)
 *    + ProductSyncEvent 발행 → 커밋 후 FastAPI 색인 메타데이터 동기화.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class OrdersService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final MemberRepository memberRepository;
    private final ProductRepository productRepository;
    private final CartRepository cartRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** 주문 목록/상세 화면용 행 (Long FK 라 JOIN FETCH 대신 조합) */
    public record OrderItemRow(OrderItem item, Product product, long lineTotal) {}

    private Member requireMember(String loginId) {
        Member member = memberRepository.findByLoginId(loginId);
        if (member == null) {
            throw new IllegalArgumentException("회원 정보를 찾을 수 없습니다.");
        }
        return member;
    }

    /** 재고 차감 + 품절 전환 + 색인 동기화 이벤트 (createOrder/directOrder 공용) */
    private void decreaseStock(Product product, int quantity) {
        int stock = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
        product.setStockQuantity(stock - quantity);
        if (product.getStockQuantity() <= 0) {
            product.setStockQuantity(0);
            product.setStatus("SOLD_OUT");   // schema.sql: STOCK=0 + SOLD_OUT 표준 조합
        }
        // 챗봇 검색 결과의 재고/품절 안내 정합을 위해 커밋 후 재색인 (AFTER_COMMIT)
        eventPublisher.publishEvent(ProductSyncEvent.upsert(product.getProductId()));
    }

    /** 장바구니 전체 주문 생성 (팀원 createOrder 로직 유지 + 재고 차감 보강) */
    public Orders createOrder(String loginId) {
        Member member = requireMember(loginId);

        List<Cart> carts = cartRepository.findByMemberIdOrderByCreatedAtDesc(
                member.getMemberId());
        if (carts == null || carts.isEmpty()) {
            throw new IllegalArgumentException("장바구니가 비어 있습니다.");
        }

        // [동시성] 상품 행 잠금 순서를 productId 오름차순으로 고정 — 다중 상품을
        // 서로 반대 순서로 잠그는 두 주문 간 교착(deadlock)을 방지한다.
        // (주문 상세의 표시 순서는 ORDER_ITEM.ID(입력순) 기준이라 화면 영향 없음)
        carts = new ArrayList<>(carts);
        carts.sort(Comparator.comparing(Cart::getProductId));

        // 1차: 전체 재고 검증 + 합계 (부분 주문 방지 — 하나라도 부족하면 전체 거절)
        // findByIdForUpdate(행 잠금)로 조회 — 커밋까지 잠금이 유지돼 검증-차감이 직렬화된다.
        long totalPrice = 0;
        List<Product> products = new ArrayList<>();
        for (Cart cart : carts) {
            Product product = productRepository.findByIdForUpdate(cart.getProductId()).orElse(null);
            if (product == null) {
                throw new IllegalArgumentException("판매가 종료된 상품이 장바구니에 있습니다.");
            }
            Integer quantity = cart.getQuantity();
            int stock = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
            if (stock < quantity) {
                throw new IllegalArgumentException(product.getName() + " 상품의 재고가 부족합니다.");
            }
            long price = product.getPrice() == null ? 0L : product.getPrice();
            totalPrice += price * quantity;
            products.add(product);
        }

        Orders order = new Orders();
        order.setMemberId(member.getMemberId());
        order.setTotalPrice(totalPrice);
        order.setOrderStatus(Orders.STATUS_PENDING);
        order.setOrderDate(LocalDateTime.now());
        Orders savedOrder = orderRepository.save(order);

        // 2차: 주문 상세 생성 + 재고 차감 (PRICE = 주문 시점 단가 스냅샷)
        for (int i = 0; i < carts.size(); i++) {
            Cart cart = carts.get(i);
            Product product = products.get(i);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrderId(savedOrder.getOrderId());
            orderItem.setProductId(product.getProductId());
            orderItem.setQuantity(cart.getQuantity());
            orderItem.setPrice(product.getPrice());
            orderItem.setProductName(product.getName());
            orderItemRepository.save(orderItem);

            decreaseStock(product, cart.getQuantity());
        }

        cartRepository.deleteByMemberId(member.getMemberId());

        return savedOrder;
    }

    /** 바로구매 주문 생성 (팀원 directOrder 로직 유지 + 재고 차감 보강) */
    public Orders directOrder(String loginId, Long productId, Integer quantity) {
        Member member = requireMember(loginId);

        // [동시성] 행 잠금 조회 — createOrder 와 동일하게 검증-차감을 직렬화 (초과판매 방지)
        Product product = productRepository.findByIdForUpdate(productId).orElse(null);
        if (product == null) {
            throw new IllegalArgumentException("상품 정보를 찾을 수 없습니다.");
        }

        if (quantity == null || quantity < 1) {
            quantity = 1;
        }

        int stock = product.getStockQuantity() == null ? 0 : product.getStockQuantity();
        if (stock < quantity) {
            throw new IllegalArgumentException("재고가 부족합니다.");
        }

        long price = product.getPrice() == null ? 0L : product.getPrice();
        long totalPrice = price * quantity;

        Orders order = new Orders();
        order.setMemberId(member.getMemberId());
        order.setTotalPrice(totalPrice);
        order.setOrderStatus(Orders.STATUS_PENDING);
        order.setOrderDate(LocalDateTime.now());
        Orders savedOrder = orderRepository.save(order);

        OrderItem orderItem = new OrderItem();
        orderItem.setOrderId(savedOrder.getOrderId());
        orderItem.setProductId(productId);
        orderItem.setQuantity(quantity);
        orderItem.setPrice(product.getPrice());
        orderItem.setProductName(product.getName());
        orderItemRepository.save(orderItem);

        decreaseStock(product, quantity);

        return savedOrder;
    }

    /** 주문 단건 조회 (본인 주문만 — 타인 주문 열람 차단) */
    @Transactional(readOnly = true)
    public Orders findById(Long orderId, String loginId) {
        Member member = requireMember(loginId);
        Orders order = orderRepository.findById(orderId).orElse(null);
        if (order == null || !order.getMemberId().equals(member.getMemberId())) {
            return null;
        }
        return order;
    }

    /** 내 주문 목록 (팀원 getOrders 유지) */
    @Transactional(readOnly = true)
    public List<Orders> getOrders(String loginId) {
        Member member = requireMember(loginId);
        return orderRepository.findByMemberIdOrderByOrderDateDesc(member.getMemberId());
    }

    /** 주문 상세 항목 — 상품 정보 포함 행으로 구성 */
    @Transactional(readOnly = true)
    public List<OrderItemRow> getOrderItems(Long orderId) {
        List<OrderItem> items = orderItemRepository.findByOrderIdOrderByIdAsc(orderId);
        List<OrderItemRow> rows = new ArrayList<>();
        for (OrderItem item : items) {
            Product product = productRepository.findById(item.getProductId()).orElse(null);
            long price = item.getPrice() == null ? 0L : item.getPrice();
            rows.add(new OrderItemRow(item, product, price * item.getQuantity()));
        }
        return rows;
    }
}
