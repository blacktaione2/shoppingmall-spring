package com.example.shoppingmall.common;

import java.io.Serializable;

import com.example.shoppingmall.member.entity.Member;

import lombok.Getter;

/**
 * 세션 저장용 로그인 회원 요약 DTO.
 *
 * 화면 계약: 메인 헤더(fragments/header.html)가 ${session.loginMember.name},
 * ${session.loginMember.role} 를 기대한다. Member 엔티티를 세션에 그대로 넣으면
 * 비밀번호 해시까지 세션에 실리고 직렬화/영속성 컨텍스트 이슈가 있어 요약 DTO 로 분리.
 * (member 템플릿이 쓰는 session.memId/memName/memRole 은 별도로 함께 저장 — 양쪽 화면 호환)
 */
@Getter
public class SessionMember implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Long memberId;
    private final String loginId;
    private final String name;
    private final String role;

    public SessionMember(Member member) {
        this.memberId = member.getMemberId();
        this.loginId = member.getLoginId();
        this.name = member.getName();
        this.role = member.getRole();
    }
}
