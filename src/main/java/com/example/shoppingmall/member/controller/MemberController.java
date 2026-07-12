package com.example.shoppingmall.member.controller;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import com.example.shoppingmall.common.SessionMember;
import com.example.shoppingmall.member.dto.MemberDTO;
import com.example.shoppingmall.member.entity.Member;
import com.example.shoppingmall.member.service.EmailService;
import com.example.shoppingmall.member.service.MemberService;

import jakarta.servlet.http.HttpSession;

@Controller
public class MemberController {

    @Autowired
    MemberService service;

    @Autowired
    EmailService emailService;

    @GetMapping({"/joinForm", "/member/joinForm"})
    public String joinForm() {
        return "member/joinForm";
    }

    @GetMapping({"/idCheck", "/member/idCheck"})
    @ResponseBody
    public boolean idCheck(@RequestParam("id") String id) {
        return service.idCheck(id);
    }

    @PostMapping({"/join", "/member/join"})
    public String join(MemberDTO dto, Model model) {
        try {
            Member member = service.join(dto);
            model.addAttribute("member", member);
            return "member/join";
        } catch (DataIntegrityViolationException e) {
            model.addAttribute("msg", "이미 가입된 이메일입니다.");
            return "member/joinForm";
        }
    }

    @GetMapping({"/loginForm", "/member/loginForm"})
    public String loginForm() {
        return "member/loginForm";
    }

    @PostMapping({"/login", "/member/login"})
    public String login(
            @RequestParam("id") String id,
            @RequestParam("pwd") String pwd,
            @RequestParam(value = "redirect", required = false) String redirect,
            HttpSession session, Model model) {

        Member member = service.login(id, pwd);
        if (member == null) {
            model.addAttribute("msg", "아이디 또는 비밀번호가 틀렸습니다.");
            return "member/loginForm";
        }

        // chat_token 발급 (FastAPI 연동 브릿지)
        String chatToken = UUID.randomUUID().toString();
        service.saveChatToken(member.getMemberId(), chatToken);

        session.setAttribute("loginMember", new SessionMember(member)); // 메인 헤더 계약
        session.setAttribute("memId", member.getLoginId());
        session.setAttribute("memName", member.getName());
        session.setAttribute("memRole", member.getRole());
        session.setAttribute("chatToken", chatToken);

        if (redirect != null && !redirect.isEmpty()) {
            return "redirect:/" + redirect;
        }
        return "redirect:/main";
    }

    @RequestMapping(value = {"/logout", "/member/logout"},
                    method = {RequestMethod.GET, RequestMethod.POST})
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/main?logout=true";
    }

    @GetMapping({"/mypage", "/member/mypage"})
    public String mypage(HttpSession session, Model model) {
        String id = (String) session.getAttribute("memId");
        if (id == null) return "redirect:/loginForm";
        Member member = service.mypage(id);
        model.addAttribute("member", member);
        return "member/mypage";
    }

    @PostMapping({"/update", "/member/update"})
    public String update(MemberDTO dto, HttpSession session, Model model) {
        try {
            Member member = service.update(dto);
            session.setAttribute("memName", member.getName()); // 헤더 이름 갱신
            session.setAttribute("loginMember", new SessionMember(member)); // 메인 헤더 동기화
            model.addAttribute("member", member);
            model.addAttribute("msg", "회원정보가 수정되었습니다.");
        } catch (IllegalArgumentException e) {
            model.addAttribute("member", service.mypage(dto.getId()));
            model.addAttribute("error", e.getMessage());
        }
        return "member/mypage";
    }

    @GetMapping({"/delete", "/member/delete"})
    public String delete(HttpSession session) {
        String id = (String) session.getAttribute("memId");
        service.delete(id);
        session.invalidate();
        return "redirect:/main?msg=withdraw_success";
    }

    @GetMapping({"/findIdForm", "/member/findIdForm"})
    public String findIdForm() {
        return "member/findIdForm";
    }

    @PostMapping({"/findId", "/member/findId"})
    public String findId(
            @RequestParam("name") String name,
            @RequestParam("email") String email,
            Model model) {
        String id = service.findId(name, email);
        if (id == null) {
            model.addAttribute("msg", "일치하는 회원 정보가 없습니다.");
            return "member/findIdForm";
        }
        model.addAttribute("id", id);
        return "member/findId";
    }

    @GetMapping({"/findPwdForm", "/member/findPwdForm"})
    public String findPwdForm() {
        return "member/findPwdForm";
    }

    @PostMapping({"/findPwd", "/member/findPwd"})
    public String findPwd(
            @RequestParam("id") String id,
            @RequestParam("email") String email,
            Model model) {
        try {
            boolean result = service.findPwd(id, email);
            if (!result) {
                model.addAttribute("msg", "일치하는 회원 정보가 없습니다.");
                return "member/findPwdForm";
            }
        } catch (Exception e) {
            model.addAttribute("msg", "이메일 발송에 실패했습니다.");
            return "member/findPwdForm";
        }
        return "member/findPwd";
    }

    @PostMapping({"/sendCode", "/member/sendCode"})
    @ResponseBody
    public String sendCode(@RequestParam("email") String email) {
        try {
            emailService.sendCode(email);
            return "ok";
        } catch (Exception e) {
            return "fail";
        }
    }

    @GetMapping({"/verifyCode", "/member/verifyCode"})
    @ResponseBody
    public boolean verifyCode(
            @RequestParam("email") String email,
            @RequestParam("code") String code) {
        return emailService.verifyCode(email, code);
    }
}