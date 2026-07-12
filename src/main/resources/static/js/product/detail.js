(function () {
    "use strict";

    var input = document.getElementById("qty-input");
    var minus = document.getElementById("qty-minus");
    var plus  = document.getElementById("qty-plus");
    if (!input || !minus || !plus) return;

    var form = document.getElementById("order-form");
    var totalEl = document.getElementById("qty-total");
    var unitPrice = form ? parseInt(form.dataset.unitPrice || "0", 10) : 0;

    function formatWon(n) {
        return n.toLocaleString("ko-KR") + "원";
    }

    function updateTotal() {
        if (!totalEl || !unitPrice) return;
        var qty = parseInt(input.value, 10);
        if (isNaN(qty) || qty < 1) qty = 1;
        // 수량과 상관없이 항상 표시 (1개일 때 숨기면 이 줄의 유무로 레이아웃 높이가 바뀌어
        // 아래 버튼 위치가 들썩이는 문제가 있었음)
        totalEl.textContent = "총 " + formatWon(unitPrice * qty);
    }

    function clamp(v) {
        var min = parseInt(input.min || "1", 10);
        var max = parseInt(input.max || "999", 10);
        if (isNaN(v)) v = min;
        return Math.min(max, Math.max(min, v));
    }

    minus.addEventListener("click", function () {
        input.value = clamp(parseInt(input.value, 10) - 1);
        updateTotal();
    });
    plus.addEventListener("click", function () {
        input.value = clamp(parseInt(input.value, 10) + 1);
        updateTotal();
    });
    input.addEventListener("change", function () {
        input.value = clamp(parseInt(input.value, 10));
        updateTotal();
    });
    input.addEventListener("keydown", function (e) {
        if (e.key === "Enter") {
            e.preventDefault();
            input.value = clamp(parseInt(input.value, 10));
            updateTotal();
        }
    });

    updateTotal(); // 초기 렌더 시 합계 상태 반영

    if (form) {
        form.addEventListener("submit", function (e) {
            var loginStatus = document.getElementById("login-status");
            var isLoggedIn = loginStatus && loginStatus.value === "true";
            if (!isLoggedIn) {
                e.preventDefault();
                var goLogin = confirm("로그인이 필요한 기능입니다. 로그인 페이지로 이동할까요?");
                if (goLogin) {
                    window.location.href = form.getAttribute("data-login-url") || "/member/loginForm";
                }
                return;
            }

            var min = parseInt(input.min || "1", 10);
            var max = parseInt(input.max || "999", 10);
            var v = parseInt(input.value, 10);
            if (isNaN(v) || v < min || v > max) {
                e.preventDefault();
                input.value = clamp(v);
                alert("수량은 " + min + "개 이상 " + max + "개 이하로 입력해주세요. (재고: " + max + "개)");
                input.focus();
                return;
            }

            // [멱등성 1차 방어] 제출이 시작된 뒤 버튼을 잠가 더블클릭 중복 주문을 막는다.
            // 동기 disable 은 진행 중인 제출(submitter 판정)에 영향을 줄 수 있어 다음 틱에 처리.
            // 품절로 서버가 이미 disabled 한 버튼은 건드리지 않도록 :not([disabled]) 만 잠근다.
            setTimeout(function () {
                form.querySelectorAll('button[type="submit"]:not([disabled])').forEach(function (b) {
                    b.dataset.submitLocked = "1";
                    b.disabled = true;
                });
            }, 0);
        });

        // 뒤로가기(BFCache) 복원 시 우리가 잠근 버튼만 되살린다 (품절 disabled 는 유지)
        window.addEventListener("pageshow", function () {
            form.querySelectorAll('button[data-submit-locked="1"]').forEach(function (b) {
                b.disabled = false;
                delete b.dataset.submitLocked;
            });
        });
    }
})();

(function () {
    "use strict";

    var wrap = document.getElementById("desc-wrap");
    var text = document.getElementById("desc-text");
    var toggle = document.getElementById("desc-toggle");
    if (!wrap || !text || !toggle) return;

    // 접힌 상태에서 실제로 내용이 넘치는 경우에만 '더 보기' 버튼을 노출
    if (text.scrollHeight > text.clientHeight + 2) {
        toggle.hidden = false;
    }

    toggle.addEventListener("click", function () {
        var isCollapsed = wrap.classList.toggle("collapsed");
        toggle.textContent = isCollapsed ? "더 보기" : "접기";
    });
})();

(function () {
    "use strict";

    // 같은 카테고리 추천 상품 캐러셀: 자동 스크롤 없이 화살표 클릭으로만 이동
    var viewport = document.getElementById("related-viewport");
    var prevBtn = document.getElementById("related-prev");
    var nextBtn = document.getElementById("related-next");
    if (!viewport || !prevBtn || !nextBtn) return;

    function scrollStep() {
        // 카드 하나 폭(210px) + gap(16px) 만큼 이동. 화면이 좁으면 보이는 너비의 80%만큼 이동
        var card = viewport.querySelector(".marquee-card");
        var cardWidth = card ? card.getBoundingClientRect().width + 16 : viewport.clientWidth * 0.8;
        return cardWidth;
    }

    prevBtn.addEventListener("click", function () {
        viewport.scrollBy({ left: -scrollStep(), behavior: "smooth" });
    });
    nextBtn.addEventListener("click", function () {
        viewport.scrollBy({ left: scrollStep(), behavior: "smooth" });
    });
})();