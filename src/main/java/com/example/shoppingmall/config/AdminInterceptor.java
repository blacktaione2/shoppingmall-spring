package com.example.shoppingmall.config;

import org.springframework.web.servlet.HandlerInterceptor;

import com.example.shoppingmall.common.SessionMember;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * 관리자(ROLE=ADMIN) 전용 경로 접근 제어.
 *
 * - 비로그인      → 로그인 페이지로 리다이렉트(redirect 파라미터로 복귀 경로 전달)
 * - USER 로그인   → 메인으로 돌려보냄(권한 없음 안내)
 * 세션 속성은 로그인 시 저장되는 loginMember(SessionMember)를 기준으로 판정한다.
 */
public class AdminInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                             Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        SessionMember loginMember =
                session == null ? null : (SessionMember) session.getAttribute("loginMember");

        if (loginMember == null) {
            response.sendRedirect("/member/loginForm");
            return false;
        }
        if (!"ADMIN".equals(loginMember.getRole())) {
            response.sendRedirect("/main?msg=" + java.net.URLEncoder.encode(
                    "관리자만 접근할 수 있습니다.", java.nio.charset.StandardCharsets.UTF_8));
            return false;
        }
        return true;
    }
}
