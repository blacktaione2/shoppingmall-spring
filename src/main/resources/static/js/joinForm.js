/* ============================================================
 * joinForm.js — 회원가입 폼 보조 (kgshop 이메일 인증 흐름 통합)
 *  - 아이디 중복확인 / 이메일 중복확인
 *  - 이메일 인증번호 발송 + 검증(3분)
 *  - 인증 완료 전 가입 차단
 * ============================================================ */
(function () {
    "use strict";

    var emailVerified = false;
    var loginIdChecked = false;

    function $(id) { return document.getElementById(id); }

    // ---------- 아이디 중복확인 ----------
    var checkIdBtn = $("checkIdBtn");
    if (checkIdBtn) {
        checkIdBtn.addEventListener("click", function () {
            var loginId = $("loginId").value.trim();
            if (!loginId) { setHint("loginIdHint", "아이디를 입력하세요.", false); return; }
            fetch("/member/checkLoginId?loginId=" + encodeURIComponent(loginId))
                .then(function (r) { return r.json(); })
                .then(function (exists) {
                    if (exists) {
                        setHint("loginIdHint", "이미 사용 중인 아이디입니다.", false);
                        loginIdChecked = false;
                    } else {
                        setHint("loginIdHint", "사용 가능한 아이디입니다.", true);
                        loginIdChecked = true;
                    }
                });
        });
    }

    // ---------- 이메일 인증번호 발송 ----------
    var sendCodeBtn = $("sendCodeBtn");
    if (sendCodeBtn) {
        sendCodeBtn.addEventListener("click", function () {
            var email = $("email").value.trim();
            if (!email) { setHint("emailHint", "이메일을 입력하세요.", false); return; }

            // 중복 이메일 차단
            fetch("/member/checkEmail?email=" + encodeURIComponent(email))
                .then(function (r) { return r.json(); })
                .then(function (exists) {
                    if (exists) {
                        setHint("emailHint", "이미 가입된 이메일입니다.", false);
                        return;
                    }
                    setHint("emailHint", "인증번호 발송 중...", true);
                    var fd = new URLSearchParams();
                    fd.append("email", email);
                    fetch("/member/sendCode", { method: "POST", body: fd })
                        .then(function (r) {
                            if (r.ok) {
                                setHint("emailHint", "인증번호를 발송했습니다. 메일을 확인하세요.", true);
                                $("codeRow").style.display = "flex";
                            } else {
                                setHint("emailHint", "발송에 실패했습니다.", false);
                            }
                        });
                });
        });
    }

    // ---------- 이메일 인증번호 검증 ----------
    var verifyCodeBtn = $("verifyCodeBtn");
    if (verifyCodeBtn) {
        verifyCodeBtn.addEventListener("click", function () {
            var email = $("email").value.trim();
            var code = $("authcode").value.trim();
            if (!code) { setHint("codeHint", "인증번호를 입력하세요.", false); return; }
            fetch("/member/verifyCode?email=" + encodeURIComponent(email) + "&code=" + encodeURIComponent(code))
                .then(function (r) { return r.json(); })
                .then(function (ok) {
                    if (ok) {
                        setHint("codeHint", "이메일 인증이 완료되었습니다.", true);
                        emailVerified = true;
                    } else {
                        setHint("codeHint", "인증번호가 올바르지 않거나 만료되었습니다.", false);
                        emailVerified = false;
                    }
                });
        });
    }

    // ---------- 가입 제출 검증 ----------
    var joinForm = $("joinForm");
    if (joinForm) {
        joinForm.addEventListener("submit", function (e) {
            if (!loginIdChecked) {
                e.preventDefault();
                alert("아이디 중복확인을 해주세요.");
                return;
            }
            if (!emailVerified) {
                e.preventDefault();
                alert("이메일 인증을 완료해주세요.");
                return;
            }
            var pw = $("password").value;
            var pw2 = $("password2") ? $("password2").value : pw;
            if (pw !== pw2) {
                e.preventDefault();
                alert("비밀번호가 일치하지 않습니다.");
            }
        });
    }

    function setHint(id, msg, ok) {
        var el = $(id);
        if (!el) return;
        el.textContent = msg;
        el.className = "hint " + (ok ? "ok" : "no");
    }
})();
