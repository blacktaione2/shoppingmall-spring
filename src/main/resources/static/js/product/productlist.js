(function () {
    "use strict";

    // 상품 목록 페이지의 장바구니 폼: 비로그인 상태면 제출을 막고 로그인 페이지로 안내
    document.addEventListener("submit", function (e) {
        var form = e.target;
        if (!form.classList || !form.classList.contains("cart-form")) return;
        if (typeof IS_LOGGED_IN !== "undefined" && IS_LOGGED_IN) {
            // 로그인 상태: 정상 제출 진행. 연타로 인한 중복 담기 방지를 위해 버튼을 바로 비활성화.
            var submitBtn = form.querySelector("button[type=submit]");
            if (submitBtn && !submitBtn.disabled) {
                submitBtn.disabled = true;
                submitBtn.dataset.tempDisabled = "true"; // 품절로 인한 서버측 disabled와 구분하기 위한 표시
                submitBtn.dataset.originalText = submitBtn.textContent;
                submitBtn.textContent = "담는 중...";
            }
            return;
        }

        e.preventDefault();
        var goLogin = confirm("로그인이 필요한 기능입니다. 로그인 페이지로 이동할까요?");
        if (goLogin) {
            window.location.href = (typeof LOGIN_URL !== "undefined" && LOGIN_URL) || "/member/loginForm";
        }
    });

    // 페이지가 캐시(bfcache)에서 복원될 때, "우리가 직접 비활성화했던" 버튼만 원복 (품절 버튼은 건드리지 않음)
    window.addEventListener("pageshow", function () {
        document.querySelectorAll('.cart-form button[type=submit][data-temp-disabled="true"]').forEach(function (btn) {
            btn.disabled = false;
            if (btn.dataset.originalText) btn.textContent = btn.dataset.originalText;
            delete btn.dataset.tempDisabled;
        });
    });
})();