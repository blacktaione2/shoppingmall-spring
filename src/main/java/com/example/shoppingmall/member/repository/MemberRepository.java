package com.example.shoppingmall.member.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shoppingmall.member.entity.Member;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Member findByLoginId(String loginId);

    Member findByNameAndEmail(String name, String email);

    Member findByLoginIdAndEmail(String loginId, String email);
}