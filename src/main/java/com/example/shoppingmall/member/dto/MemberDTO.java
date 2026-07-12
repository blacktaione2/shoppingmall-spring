package com.example.shoppingmall.member.dto;

import lombok.Data;

@Data
public class MemberDTO {

    private String id;           // 로그인 아이디 (LOGIN_ID)
    private String pwd;          // 새 비밀번호 (가입/변경 시)
    private String currentPwd;   // 현재 비밀번호 (변경 확인용)
    private String name;
    private String gender;       // 'M' / 'F' / 'OTHER'
    private String birthDate;    // 폼에서 yyyy-MM-dd 문자열로 받음
    private String email;
    private String phone;
    private String address;      // 단일 주소
}