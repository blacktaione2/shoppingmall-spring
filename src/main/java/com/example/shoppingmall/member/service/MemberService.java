package com.example.shoppingmall.member.service;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import com.example.shoppingmall.member.dto.MemberDTO;
import com.example.shoppingmall.member.entity.Member;
import com.example.shoppingmall.member.repository.MemberRepository;

@Service
public class MemberService {

    private static final Logger log = LoggerFactory.getLogger(MemberService.class);

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private BCryptPasswordEncoder passwordEncoder;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private DataSource dataSource;

    // 아이디 중복 확인 (true = 이미 존재하는 아이디)
    public boolean idCheck(String id) {
        return memberRepository.findByLoginId(id) != null;
    }

    // 생년월일 문자열(yyyy-MM-dd) → LocalDate 변환 (빈 값이면 null)
    private LocalDate parseBirth(String birthDate) {
        if (birthDate == null || birthDate.isEmpty()) return null;
        return LocalDate.parse(birthDate, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
    }

    // 회원가입
    public Member join(MemberDTO dto) {
        Member member = new Member();
        member.setLoginId(dto.getId());
        member.setPassword(passwordEncoder.encode(dto.getPwd()));
        member.setName(dto.getName());
        member.setGender(dto.getGender());
        member.setBirthDate(parseBirth(dto.getBirthDate()));
        member.setEmail(dto.getEmail());
        member.setPhone(dto.getPhone());
        member.setAddress(dto.getAddress());
        member.setRole("USER");
        member.setStatus("ACTIVE");
        member.setVerified("N");
        member.setCreatedAt(LocalDateTime.now());
        member.setUpdatedAt(LocalDateTime.now());
        return memberRepository.save(member);
    }

    // 로그인
    public Member login(String id, String pwd) {
        Member member = memberRepository.findByLoginId(id);
        if (member == null) return null;
        if (!passwordEncoder.matches(pwd, member.getPassword())) return null;
        return member;
    }

    // 마이페이지
    public Member mypage(String loginId) {
        return memberRepository.findByLoginId(loginId);
    }

    // 회원정보 수정
    public Member update(MemberDTO dto) {
        Member member = memberRepository.findByLoginId(dto.getId());
        if (member == null) return null;

        // 비밀번호 변경 요청 시: 현재 비밀번호가 일치해야만 변경
        if (dto.getPwd() != null && !dto.getPwd().isEmpty()) {
            if (dto.getCurrentPwd() == null || dto.getCurrentPwd().isEmpty()
                    || !passwordEncoder.matches(dto.getCurrentPwd(), member.getPassword())) {
                throw new IllegalArgumentException("현재 비밀번호가 일치하지 않습니다.");
            }
            member.setPassword(passwordEncoder.encode(dto.getPwd()));
        }

        member.setName(dto.getName());
        member.setGender(dto.getGender());
        member.setBirthDate(parseBirth(dto.getBirthDate()));
        member.setEmail(dto.getEmail());
        member.setPhone(dto.getPhone());
        member.setAddress(dto.getAddress());
        member.setUpdatedAt(LocalDateTime.now());
        return memberRepository.save(member);
    }

    // 회원 탈퇴 (소프트 삭제)
    // CART/ORDERS/CHAT_TOKEN/CHAT_HISTORY/CHAT_SESSION 이 MEMBER_ID를 FK로 참조하고
    // CASCADE 삭제가 아니라서, MEMBER 행을 실제로 지우면 FK 위반(500)이 난다.
    // → 행은 남기고 STATUS만 비활성화 + 개인정보 익명화.
    // LOGIN_ID/EMAIL은 UNIQUE 제약이라 원래 값을 그대로 두면 재가입이 막히므로
    // withdrawn_{memberId} 형태로 치환해 원래 아이디/이메일을 즉시 반납한다.
    // (로그인은 별도 분기 없이도 findByLoginId(원래 아이디)가 더 이상 찾지 못해 자동 차단됨)
    public void delete(String loginId) {
        Member member = memberRepository.findByLoginId(loginId);
        if (member == null) return;

        String tag = "withdrawn_" + member.getMemberId();
        member.setLoginId(tag);
        member.setEmail(tag + "@withdrawn.local");
        member.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        member.setName("탈퇴회원");
        member.setPhone(null);
        member.setAddress(null);
        member.setGender(null);
        member.setBirthDate(null);
        member.setCiValue(null);
        member.setStatus("INACTIVE");
        member.setUpdatedAt(LocalDateTime.now());
        memberRepository.save(member);
    }

    // 아이디 찾기
    public String findId(String name, String email) {
        Member member = memberRepository.findByNameAndEmail(name, email);
        return member != null ? member.getLoginId() : null;
    }

    // 비밀번호 찾기 (임시 비밀번호 발송)
    public boolean findPwd(String id, String email) {
        Member member = memberRepository.findByLoginIdAndEmail(id, email);
        if (member == null) return false;

        String tempPwd = "temp" + (int)(Math.random() * 10000);
        member.setPassword(passwordEncoder.encode(tempPwd));
        member.setUpdatedAt(LocalDateTime.now());
        memberRepository.save(member);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(email);
        message.setSubject("[쇼핑몰] 임시 비밀번호 안내");
        message.setText("임시 비밀번호: " + tempPwd + "\n로그인 후 반드시 비밀번호를 변경해주세요.");
        mailSender.send(message);

        return true;
    }

    // 로그인 시 CHAT_TOKEN 발급/갱신 (Oracle MERGE) — FastAPI 회원 식별 브릿지
    public void saveChatToken(Long memberId, String chatToken) {
        String sql =
            "MERGE INTO chat_token ct " +
            "USING (SELECT ? AS member_id FROM dual) src " +
            "ON (ct.member_id = src.member_id) " +
            "WHEN MATCHED THEN UPDATE SET " +
            "    ct.chat_token = ?, ct.expire_date = SYSTIMESTAMP + INTERVAL '1' DAY " +
            "WHEN NOT MATCHED THEN INSERT (member_id, chat_token, expire_date) " +
            "    VALUES (?, ?, SYSTIMESTAMP + INTERVAL '1' DAY)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, memberId);
            ps.setString(2, chatToken);
            ps.setLong(3, memberId);
            ps.setString(4, chatToken);
            ps.executeUpdate();
        } catch (Exception e) {
            // 저장 실패 시 세션 토큰과 DB 가 불일치해 챗봇 주문조회가 조용히 실패한다.
            // (로그인 자체는 성공 처리 — 챗봇은 부가 기능이라 로그인을 막지 않는다)
            log.error("chat_token 저장 실패 — 세션/DB 토큰 불일치, 챗봇 회원 기능 제한: memberId={}, cause={}",
                    memberId, e.getMessage());
        }
    }
}