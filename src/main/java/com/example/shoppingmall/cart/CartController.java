package com.example.shoppingmall.cart;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.shoppingmall.common.SessionMember;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

/**
 * 장바구니 컨트롤러 — 팀원 CartController 흐름 이식 (스텁 교체).
 *
 * [통합 시 변경 사항 — 기존 코드/UI 우선 원칙]
 *  · 인증: 팀원의 Principal 방식은 세션 수동 인증 구조(전체 permitAll)에서 항상
 *    null 이라 세션 loginMember 기반으로 전환.
 *  · URL/파라미터: 기존 화면 계약(헤더 /cart/list, 폼 name="count")을 정본으로 하고
 *    팀원 계약(GET /cart, quantity)은 별칭/보조 파라미터로 함께 수용.
 *  · /cart/add: 팀원의 @ResponseBody 텍스트 응답 대신, 기존 화면이 일반 form POST 라
 *    redirect + 플래시 메시지로 전환(페이지 흐름 유지).
 *  · [버그 수정] 항상 상품 상세로 리다이렉트하던 것을, 담기를 누른 원래 화면
 *    (상품 목록의 필터 상태 포함)으로 돌아가도록 Referer 기반으로 변경. Referer 는
 *    조작 가능한 헤더라 호스트는 버리고 경로+쿼리만 추출해 오픈 리다이렉트를 방지한다
 *    (Spring 의 "redirect:" 접두사는 상대경로를 항상 현재 앱 컨텍스트 안에서만 해석).
 */
@Controller
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    private SessionMember loginMember(HttpSession session) {
        return (SessionMember) session.getAttribute("loginMember");
    }

    /** Referer 헤더에서 경로+쿼리만 추출(호스트 무시). 파싱 실패/부재 시 null. */
    private String refererPathAndQuery(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null || referer.isBlank()) return null;
        try {
            URI uri = URI.create(referer);
            String path = uri.getRawPath();
            String query = uri.getRawQuery();
            if (path == null || path.isBlank()) return null;
            return query != null ? path + "?" + query : path;
        } catch (Exception e) {
            return null;   // 형식이 이상한 Referer 는 무시하고 폴백 경로 사용
        }
    }

    @PostMapping("/cart/add")
    public String add(@RequestParam("productId") Long productId,
                      @RequestParam(value = "count", required = false) Integer count,
                      @RequestParam(value = "quantity", required = false) Integer quantity,
                      HttpServletRequest request, HttpSession session) {

        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }

        // 기존 화면(count) 우선, 팀원 계약(quantity) 보조
        Integer qty = (count != null) ? count : quantity;
        String msg;
        try {
            cartService.addCart(member.getLoginId(), productId, qty);
            msg = "장바구니에 담았습니다.";
        } catch (IllegalArgumentException e) {
            msg = e.getMessage();
        }

        String target = refererPathAndQuery(request);
        if (target == null) {
            target = "/product/detail?id=" + productId;   // Referer 없을 때만 상세로 폴백
        }
        String separator = target.contains("?") ? "&" : "?";
        return "redirect:" + target + separator + "msg="
                + URLEncoder.encode(msg, StandardCharsets.UTF_8);
    }

    @GetMapping({"/cart/list", "/cart"})
    public String list(@RequestParam(value = "msg", required = false) String msg,
                       HttpSession session, Model model) {

        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }

        List<CartService.CartRow> cartList = cartService.getCartList(member.getLoginId());
        long totalPrice = cartList.stream().mapToLong(CartService.CartRow::lineTotal).sum();

        model.addAttribute("cartList", cartList);
        model.addAttribute("totalPrice", totalPrice);
        model.addAttribute("msg", msg);
        return "cart/list";
    }

    @PostMapping("/cart/increase/{cartId}")
    public String increase(@PathVariable("cartId") Long cartId, HttpSession session) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        cartService.increase(cartId, member.getLoginId());
        return "redirect:/cart/list";
    }

    @PostMapping("/cart/decrease/{cartId}")
    public String decrease(@PathVariable("cartId") Long cartId, HttpSession session) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        cartService.decrease(cartId, member.getLoginId());
        return "redirect:/cart/list";
    }

    @PostMapping("/cart/delete/{cartId}")
    public String delete(@PathVariable("cartId") Long cartId, HttpSession session) {
        SessionMember member = loginMember(session);
        if (member == null) {
            return "redirect:/member/loginForm";
        }
        cartService.delete(cartId, member.getLoginId());
        return "redirect:/cart/list";
    }
}
