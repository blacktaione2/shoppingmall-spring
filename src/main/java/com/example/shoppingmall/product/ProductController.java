package com.example.shoppingmall.product;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;

/**
 * 사용자 상품 화면 컨트롤러 (productlist.html / detail.html 계약 충족).
 *
 * 모델 계약: productList, category, keyword, lowStockOnly, msg, warn
 */
@Controller
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping("/product/list")
    public String list(@RequestParam(value = "category", required = false) String category,
                       @RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "lowStockOnly", required = false,
                                     defaultValue = "false") boolean lowStockOnly,
                       @RequestParam(value = "msg", required = false) String msg,
                       Model model) {

        List<Product> productList = productService.search(category, keyword, lowStockOnly);

        model.addAttribute("productList", productList);
        model.addAttribute("category", category);
        model.addAttribute("keyword", keyword);
        model.addAttribute("lowStockOnly", lowStockOnly);
        model.addAttribute("msg", msg);
        if (productList.isEmpty()) {
            model.addAttribute("warn", "조건에 맞는 상품이 없습니다.");
        }
        return "product/productlist";
    }

    @GetMapping("/product/detail")
    public String detail(@RequestParam("id") Long id,
                         @RequestParam(value = "msg", required = false) String msg,
                         Model model) {
        Product product = productService.findById(id);
        if (product == null) {
            return "redirect:/product/list?msg=존재하지 않는 상품입니다.";
        }
        model.addAttribute("product", product);
        model.addAttribute("msg", msg);
        // 같은 카테고리 추천 캐러셀 (템플릿은 th:if 로 null/빈 리스트 방어 — 없으면 섹션 미표시)
        model.addAttribute("relatedProducts",
                productService.relatedProducts(product.getCategory(), product.getProductId(), 10));
        return "product/detail";
    }
}
