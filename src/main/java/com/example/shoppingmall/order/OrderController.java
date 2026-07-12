package com.example.shoppingmall.order;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.shoppingmall.common.SessionMember;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * 주문 컨트롤러 — 팀원 OrdersController 흐름 이식 (스텁 교체).
 *
 * [통합 시 변경 사항 — 기존 코드/UI 우선 원칙]
 *  · 인증: Principal → 세션 loginMember (전체 permitAll 구조 정합).
 *  · URL: 기존 화면 계약(/order/direct, /order/list)을 정본으로, 팀원 계약
 *    (/orders/checkout, /orders/list, /orders/direct, /orders/{id})은 별칭 수용.
 *  · 팀원의 redirect:/payment/{id} 는 결제 화면/컨트롤러가 존재하지 않아
 *    주문완료 페이지(/orders/complete/{id})로 연결(원본 의도 = 주문 확정 흐름).
 *  · 조회 시 본인 주문만 접근 가능 (서비스에서 소유권 검증).
 */
@Controller
@RequiredArgsConstructor
public class OrderController {

    private final OrdersService ordersService;

    private SessionMember loginMember(HttpSession session) {
        return (SessionMember) session.getAttribute("loginMember");
    }

    /** 바로구매 (detail.html formaction="/order/direct", name="count") */
    @PostMapping({"/order/direct", "/orders/direct"})
    public String directOrder(@RequestParam("productId") Long productId,
                              @RequestParam(value = "count", required = false) Integer count,
                              @RequestParam(value = "quantity", required = false) Integer quantity,
                              HttpSession session, RedirectAttributes ra) {

        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }

        Integer qty = (count != null) ? count : quantity;
        try {
            Orders order = ordersService.directOrder(member.getLoginId(), productId, qty);
            return "redirect:/orders/complete/" + order.getOrderId();
        } catch (IllegalArgumentException e) {
            ra.addAttribute("msg", e.getMessage());
            return "redirect:/product/detail?id=" + productId;
        }
    }

    /** 장바구니 전체 주문 (장바구니 화면의 '주문하기' 버튼) */
    /**
     * [멱등성] POST 전용 — GET 허용 시 URL 직접 접근/새로고침만으로 주문이 생성되는
     * 부수효과가 있었다(팀원 별칭 계약이었으나 실사용처는 cart/list.html 의 POST 폼뿐).
     */
    @PostMapping("/orders/checkout")
    public String checkout(HttpSession session, RedirectAttributes ra) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        try {
            Orders order = ordersService.createOrder(member.getLoginId());
            return "redirect:/orders/complete/" + order.getOrderId();
        } catch (IllegalArgumentException e) {
            ra.addAttribute("msg", e.getMessage());
            return "redirect:/cart/list";
        }
    }

    /** 주문 완료 페이지 */
    @GetMapping("/orders/complete/{id}")
    public String orderComplete(@PathVariable("id") Long id,
                                HttpSession session, Model model) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        Orders order = ordersService.findById(id, member.getLoginId());
        if (order == null) {
            return "redirect:/order/list";
        }
        model.addAttribute("order", order);
        model.addAttribute("items", ordersService.getOrderItems(id));
        return "orders/complete";
    }

    /** 주문 목록 (헤더 링크 /order/list 정본, 팀원 /orders/list 별칭) */
    @GetMapping({"/order/list", "/orders/list"})
    public String orderList(HttpSession session, Model model) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        List<Orders> orders = ordersService.getOrders(member.getLoginId());
        model.addAttribute("orders", orders);
        return "orders/list";
    }

    /** 주문 상세 (본인 주문만) */
    @GetMapping("/orders/{id:\\d+}")
    public String orderDetail(@PathVariable("id") Long id,
                              HttpSession session, Model model) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        Orders order = ordersService.findById(id, member.getLoginId());
        if (order == null) {
            return "redirect:/order/list";
        }
        model.addAttribute("order", order);
        model.addAttribute("items", ordersService.getOrderItems(id));
        return "orders/detail";
    }
}
