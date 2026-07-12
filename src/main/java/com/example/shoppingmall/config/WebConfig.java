package com.example.shoppingmall.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * MVC 공통 설정 — 관리자 경로 보호 인터셉터 등록.
 *
 * SecurityConfig(member.config)는 팀 결정대로 전체 permitAll + 세션 수동 인증을
 * 유지하므로, 관리자 전용 화면/액션은 세션 롤 기반 인터셉터로 차단한다.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AdminInterceptor())
                .addPathPatterns(
                        "/admin/**",          // 관리자 상품 목록 + reindex-all
                        "/product/form",      // 상품 등록 폼
                        "/product/save",      // 상품 등록
                        "/product/edit",      // 상품 수정 폼
                        "/product/update",    // 상품 수정
                        "/product/delete"     // 상품 삭제
                );
    }
}
