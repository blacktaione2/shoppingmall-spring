package com.example.shoppingmall.member.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shoppingmall.member.entity.EmailVerify;

public interface EmailVerifyRepository extends JpaRepository<EmailVerify, String> {
}