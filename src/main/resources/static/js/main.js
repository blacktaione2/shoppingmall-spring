(function () {
    "use strict";

    var toast = document.getElementById("flash-toast");
    if (toast) {
        toast.addEventListener("animationend", function () {
            toast.remove();
        });

        // 새로고침 시 토스트가 다시 뜨지 않도록 주소창의 msg 파라미터 제거
        if (window.history && window.history.replaceState) {
            try {
                var url = new URL(window.location.href);
                url.searchParams.delete("msg");
                window.history.replaceState({}, document.title, url.pathname + url.search + url.hash);
            } catch (err) {
                // sandbox(about:srcdoc) 등 history API가 막힌 환경에서는 무시
            }
        }
    }

    // ---------- 홈 마퀴(랜덤 상품 슬라이드) 컨트롤 ----------
    var reduceMotion = window.matchMedia &&
        window.matchMedia("(prefers-reduced-motion: reduce)").matches;

    document.querySelectorAll(".marquee-wrap").forEach(function (wrap) {
        var track = wrap.querySelector(".marquee-track");
        if (!track) return;

        var viewport = wrap.querySelector(".marquee-viewport") || wrap;

        if (reduceMotion) {
            // 모션 최소화 환경: 자동 스크롤 없이 가로 스크롤만 허용, 화살표는 스크롤 이동으로 대체
            viewport.style.overflowX = "auto";
            var leftBtnRM = wrap.querySelector(".marquee-arrow-left");
            var rightBtnRM = wrap.querySelector(".marquee-arrow-right");
            if (leftBtnRM) leftBtnRM.addEventListener("click", function () {
                viewport.scrollBy({ left: -240, behavior: "smooth" });
            });
            if (rightBtnRM) rightBtnRM.addEventListener("click", function () {
                viewport.scrollBy({ left: 240, behavior: "smooth" });
            });
            return;
        }

        var pos = 0;
        var baseSpeed = 0.4;   // 기본 자동 흐름 속도 (px/frame)
        var speed = baseSpeed;
        var hovering = false;
        var jumping = false;    // true인 동안은 컨베이어 흐름을 멈추고 목표 지점까지만 정확히 이동
        var pendingJump = 0;    // 클릭으로 남은 이동 거리(px). 부호: +는 다음 카드 방향, -는 이전 카드 방향
        var easeFactor = 0.3;   // 목표 지점까지 매 프레임 몇 %씩 좁혀갈지 (클수록 더 스냅감 있게 빨리 도착)

        var halfWidth = 0;   // 리스트가 2번 복제돼있으므로 절반이 한 바퀴
        var cardStep = 230;  // 카드 1개 + 간격만큼의 실제 이동 거리 (측정 실패 시 대비한 기본값)
        var jumpCount = 1;   // 화살표 클릭 시 이동할 카드 수

        // 카드 폭/간격, 트랙 전체 폭을 다시 측정해서 halfWidth/cardStep/jumpCount 갱신.
        // 이미지 로드나 창 크기 변경으로 실제 레이아웃이 바뀐 뒤에도 반드시 다시 호출해야
        // 무한 루프 리셋 지점이 카드 경계와 어긋나지 않음 (어긋나면 카드가 커 보이거나
        // 카드 사이에 빈 공백이 보이는 것처럼 느껴짐).
        function measure() {
            halfWidth = track.scrollWidth / 2;

            var cardEls = track.querySelectorAll(".marquee-card");
            if (cardEls.length >= 2) {
                cardStep = cardEls[1].offsetLeft - cardEls[0].offsetLeft;
            }

            // 화면에 보이는 카드 수를 측정해서, 그보다 1개 적게 이동 (연속성 유지 + 한 번에 여러 개 이동)
            var visibleCount = Math.max(1, Math.round(wrap.clientWidth / cardStep));
            jumpCount = Math.max(1, visibleCount - 1);

            // 재측정으로 halfWidth가 바뀌었을 수 있으니, 현재 위치를 새 루프 범위 안으로 보정
            if (halfWidth > 0) {
                pos = ((pos % halfWidth) + halfWidth) % halfWidth - halfWidth;
            }
        }

        measure();

        // 이미지가 늦게 로드되면 카드 실측 폭이 바뀔 수 있으므로, 트랙 안 이미지들이
        // 전부 로드된 뒤 한 번 더 재측정
        var trackImgs = track.querySelectorAll("img");
        var pendingImgs = 0;
        trackImgs.forEach(function (img) {
            if (img.complete) return;
            pendingImgs++;
            img.addEventListener("load", onImgSettle);
            img.addEventListener("error", onImgSettle);
        });
        function onImgSettle() {
            pendingImgs--;
            if (pendingImgs <= 0) measure();
        }

        // 창 크기 변경(반응형 카드 폭 변경 포함) 시에도 재측정
        var resizeTimer = null;
        window.addEventListener("resize", function () {
            clearTimeout(resizeTimer);
            resizeTimer = setTimeout(measure, 150);
        });

        function restingSpeed() {
            return hovering ? 0 : baseSpeed;
        }

        function loop() {
            if (!jumping) {
                pos -= speed; // 기본 컨베이어 흐름 (점프 중에는 멈춰서 목표 지점이 밀리지 않게 함)
            }

            if (pendingJump !== 0) {
                var step = pendingJump * easeFactor;
                if (Math.abs(step) < 0.5) step = pendingJump; // 아주 작은 잔여값은 한 번에 정리
                pos -= step;
                pendingJump -= step;
                if (pendingJump === 0) {
                    jumping = false;
                    speed = restingSpeed(); // 착지 후 자동 흐름 재개(호버 중이면 계속 정지 유지)
                }
            }

            if (pos <= -halfWidth) pos += halfWidth; // 끊김 없이 루프
            if (pos > 0) pos -= halfWidth;
            track.style.transform = "translateX(" + pos + "px)";
            requestAnimationFrame(loop);
        }
        requestAnimationFrame(loop);

        function jumpCards(dir) {
            // 현재 위치를 카드 격자에 맞춰 정렬한 뒤, 그 지점 기준으로 jumpCount칸 이동한 곳을 목표로 삼는다.
            // 이렇게 하면 애니메이션이 끝났을 때 카드가 잘리지 않고 정확히 경계에 맞춰 보인다.
            var traveled = -pos; // 시작점 기준 지금까지 흘러온 거리(양수)
            var gridIndex = dir > 0
                ? Math.floor(traveled / cardStep) + jumpCount
                : Math.ceil(traveled / cardStep) - jumpCount;
            var targetPos = -(gridIndex * cardStep);

            jumping = true;
            pendingJump = pos - targetPos;
        }

        var leftBtn = wrap.querySelector(".marquee-arrow-left");
        var rightBtn = wrap.querySelector(".marquee-arrow-right");
        if (leftBtn) leftBtn.addEventListener("click", function () { jumpCards(-1); });
        if (rightBtn) rightBtn.addEventListener("click", function () { jumpCards(1); });

        // 마우스 올리면 정지, 벗어나면 재개 (진행 중인 점프는 그대로 마무리됨)
        wrap.addEventListener("mouseenter", function () {
            hovering = true;
            if (!jumping) speed = 0;
        });
        wrap.addEventListener("mouseleave", function () {
            hovering = false;
            if (!jumping) speed = baseSpeed;
        });
    });
})();