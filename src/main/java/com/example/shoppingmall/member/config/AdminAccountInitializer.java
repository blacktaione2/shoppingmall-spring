package com.example.shoppingmall.member.config;

import java.time.LocalDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.shoppingmall.member.entity.Member;
import com.example.shoppingmall.member.repository.MemberRepository;

@Component
public class AdminAccountInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final MemberRepository memberRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    // 운영에서는 환경변수(ADMIN_LOGIN_ID/ADMIN_PASSWORD)로 교체 — 하드코딩 노출 방지
    @Value("${app.admin.login-id:admin}")
    private String adminLoginId;

    @Value("${app.admin.password:admin1234}")
    private String adminPassword;

    public AdminAccountInitializer(MemberRepository memberRepository,
                                   BCryptPasswordEncoder passwordEncoder) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // 이미 admin 계정이 있으면 생성하지 않음
        if (memberRepository.findByLoginId(adminLoginId) != null) {
            return;
        }

        Member admin = new Member();
        admin.setLoginId(adminLoginId);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setName("관리자");
        admin.setEmail("admin@shop.com");
        admin.setRole("ADMIN");
        admin.setStatus("ACTIVE");
        admin.setVerified("Y");
        admin.setCreatedAt(LocalDateTime.now());
        admin.setUpdatedAt(LocalDateTime.now());
        memberRepository.save(admin);

        log.info("관리자 계정 생성 완료: {}", adminLoginId);
    }
}