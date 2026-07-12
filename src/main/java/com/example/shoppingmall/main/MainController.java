package com.example.shoppingmall.main;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.shoppingmall.product.ProductService;

import lombok.RequiredArgsConstructor;

/**
 * 메인 페이지 컨트롤러.
 *
 * 모델 계약(main.html): randomProducts — 마퀴 슬라이드용 랜덤 상품
 * (템플릿이 무한 루프 연출을 위해 리스트를 2회 렌더링하므로 서버는 1회만 제공)
 */
@Controller
@RequiredArgsConstructor
public class MainController {

    private final ProductService productService;

    @GetMapping({"/", "/main"})
    public String main(@RequestParam(value = "msg", required = false) String msg,
                       Model model) {
        model.addAttribute("randomProducts", productService.randomProducts(12));
        model.addAttribute("msg", msg);
        return "main";
    }

    /**
     * AI 챗봇 전용 창.
     *
     * 헤더 "AI 상담" / 푸터 "1:1 AI 상담" / 마이페이지 "AI 추천 기록" 링크가 가리키던
     * /chatForm 404 해결. 평소 플로팅 버튼·링크는 fragments/chatbot 의 인라인 패널을 열고,
     * 이 라우트는 URL 직접 접근 시에만 동작하는 풀페이지 폴백이다.
     * 게스트도 챗봇을 쓸 수 있어야 하므로 로그인 불필요(전역 permitAll + 인터셉터 미적용 경로).
     */
    @GetMapping("/chatForm")
    public String chatForm() {
        return "chat-window";
    }

    /** member 레이아웃 헤더의 검색 폼(/search) → 상품 목록 검색으로 위임 */
    @GetMapping("/search")
    public String search(@RequestParam(value = "keyword", required = false) String keyword,
                         @RequestParam(value = "query", required = false) String query) {
        String kw = keyword != null ? keyword : (query != null ? query : "");
        return "redirect:/product/list?keyword=" + java.net.URLEncoder.encode(
                kw, java.nio.charset.StandardCharsets.UTF_8);
    }
}
