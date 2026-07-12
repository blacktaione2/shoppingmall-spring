package com.example.shoppingmall.member.service;

import java.util.Date;
import java.util.Random;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.example.shoppingmall.member.entity.EmailVerify;
import com.example.shoppingmall.member.repository.EmailVerifyRepository;

import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    @Autowired
    JavaMailSender mailSender;

    @Autowired
    EmailVerifyRepository repository;

    @Value("${spring.mail.username}")
    private String fromEmail;

    // 인증번호 6자리 생성
    private String createCode() {
        Random random = new Random();
        return String.valueOf(random.nextInt(900000) + 100000);
    }

    // 인증번호 발송
    public void sendCode(String email) throws Exception {
        String code = createCode();

        // DB 저장 (EMAIL_VERIFY)
        EmailVerify verify = new EmailVerify();
        verify.setEmail(email);
        verify.setAuthcode(code);
        verify.setLogtime(new Date());
        repository.save(verify);

        // 메일 발송
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(fromEmail);
        helper.setTo(email);
        helper.setSubject("[SHOP] 이메일 인증번호");
        helper.setText(
            "<div style='max-width:480px;margin:0 auto;padding:32px 28px;font-family:\"Apple SD Gothic Neo\",\"Malgun Gothic\",Arial,sans-serif;color:#18181b;'>" +
                "<div style='font-size:22px;font-weight:bold;letter-spacing:-0.5px;margin-bottom:24px;'>SHOP</div>" +
                "<div style='height:1px;background:#ededee;margin-bottom:28px;'></div>" +
                "<h2 style='font-size:18px;font-weight:bold;margin:0 0 10px;'>이메일 인증번호</h2>" +
                "<p style='font-size:14px;color:#54545c;margin:0 0 24px;line-height:1.6;'>아래 인증번호를 입력 창에 입력해주세요.</p>" +
                "<div style='background:#f6f6f7;border:1px solid #ededee;border-radius:10px;padding:22px;text-align:center;'>" +
                    "<span style='font-size:34px;font-weight:bold;letter-spacing:8px;color:#18181b;'>" + code + "</span>" +
                "</div>" +
                "<p style='font-size:13px;color:#9a9aa2;margin:18px 0 0;'>인증번호는 <b>3분간</b> 유효합니다.</p>" +
            "</div>", true
        );
        mailSender.send(message);
    }

    // 인증번호 확인 (3분 유효)
    public boolean verifyCode(String email, String code) {
        EmailVerify verify = repository.findById(email).orElse(null);
        if (verify == null) return false;

        long diff = new Date().getTime() - verify.getLogtime().getTime();
        if (diff > 3 * 60 * 1000) return false;

        return verify.getAuthcode().equals(code);
    }
}