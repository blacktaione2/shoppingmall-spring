package com.example.shoppingmall.product;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.shoppingmall.sync.FastApiSyncService;

import lombok.RequiredArgsConstructor;

/**
 * 관리자 상품 CRUD + FastAPI 색인 관리.
 *
 * 화면 계약(admin/products.html · product/form.html · product/edit.html):
 *  - GET  /admin/products              : productList (상태 무관 전체)
 *  - GET  /product/form  → POST /product/save
 *  - GET  /product/edit  → POST /product/update
 *  - GET  /product/delete?id=
 *  - POST /admin/products/reindex-all  : FastAPI 전체 재색인 프록시(브라우저에 ADMIN_KEY 미노출)
 * 접근 제어는 AdminInterceptor(세션 ROLE=ADMIN)가 담당한다.
 */
@Controller
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;
    private final FastApiSyncService fastApiSyncService;

    @GetMapping("/admin/products")
    public String adminList(@RequestParam(value = "msg", required = false) String msg,
                            Model model) {
        model.addAttribute("productList", productService.findAllForAdmin());
        model.addAttribute("msg", msg);
        return "admin/products";
    }

    @GetMapping("/product/form")
    public String form() {
        return "product/form";
    }

    @PostMapping("/product/save")
    public String save(@ModelAttribute Product product, RedirectAttributes ra) {
        Product saved = productService.save(product);
        ra.addAttribute("msg", "상품이 등록되었습니다. (ID: " + saved.getProductId() + ")");
        return "redirect:/admin/products";
    }

    @GetMapping("/product/edit")
    public String edit(@RequestParam("id") Long id, Model model, RedirectAttributes ra) {
        Product product = productService.findById(id);
        if (product == null) {
            ra.addAttribute("msg", "존재하지 않는 상품입니다.");
            return "redirect:/admin/products";
        }
        model.addAttribute("product", product);
        return "product/edit";
    }

    @PostMapping("/product/update")
    public String update(@ModelAttribute Product product, RedirectAttributes ra) {
        Product updated = productService.update(product);
        ra.addAttribute("msg", updated == null
                ? "존재하지 않는 상품입니다."
                : "상품이 수정되었습니다.");
        return "redirect:/admin/products";
    }

    @GetMapping("/product/delete")
    public String delete(@RequestParam("id") Long id, RedirectAttributes ra) {
        productService.delete(id);
        ra.addAttribute("msg", "상품이 삭제되었습니다.");
        return "redirect:/admin/products";
    }

    @PostMapping("/admin/products/reindex-all")
    public String reindexAll(RedirectAttributes ra) {
        boolean ok = fastApiSyncService.reindexAll();
        ra.addAttribute("msg", ok
                ? "AI 검색 인덱스 전체 재구축을 완료했습니다."
                : "AI 서버 호출에 실패했습니다. FastAPI 상태를 확인해주세요.");
        return "redirect:/admin/products";
    }
}
