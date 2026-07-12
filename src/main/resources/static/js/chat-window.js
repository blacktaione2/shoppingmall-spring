(function () {
    "use strict";

    // chat-window.js — /chatForm 전용 창(데스크톱 팝업 / 모바일·직접 접근 풀페이지)의 챗봇 로직.
    // chatbot.js 에서 파생: 대화 저장/복원·전송·SSE 파싱은 동일하고,
    // 인라인 패널 열기/닫기·배경 스크롤 잠금·팝업 열기 로직만 제거했다.
    // (이 창 자체가 챗봇이므로 열림 상태 개념(OPEN_KEY)이 필요 없다)

    function meta(name) {
        var el = document.querySelector('meta[name="' + name + '"]');
        return el ? (el.getAttribute("content") || "") : "";
    }

    var BASE_URL   = meta("fastapi-base-url") || "http://localhost:8000";
    var CHAT_TOKEN = meta("chat-token") || "";
    // [버그 수정 유지 - v13] CHAT_TOKEN 별 저장 키 분리 — 로그아웃/사용자 전환 시
    // 이전 대화가 노출되는 프라이버시 문제 방지 (chatbot.js 와 동일 키 규칙이라,
    // 인라인 패널에서 나누던 대화가 이 창에서도 그대로 이어진다)
    var STORAGE_KEY = "shoppingmall_chat_history_" + CHAT_TOKEN;
    var INITIAL_GREETING = "안녕하세요! 찾으시는 상품이나 궁금한 점을 편하게 물어보세요. 😊";

    var resetBtn  = document.querySelector(".cb-reset");
    var body      = document.getElementById("cb-body");
    var input     = document.getElementById("cb-input");
    var sendBtn   = document.getElementById("cb-send");
    var quick     = document.getElementById("cb-quick");
    var guestNote = document.getElementById("cb-guest-note");

    if (!body || !input || !sendBtn) return;

    var sending = false;

    // ---------- 대화 저장/복원 ----------
    function loadHistory() {
        try { var raw = sessionStorage.getItem(STORAGE_KEY); return raw ? JSON.parse(raw) : []; }
        catch (e) { return []; }
    }
    function saveHistory(list) {
        try { sessionStorage.setItem(STORAGE_KEY, JSON.stringify(list)); } catch (e) {}
    }
    function pushHistory(role, text) {
        var list = loadHistory();
        list.push({ role: role, text: text });
        saveHistory(list);
    }

    function appendMsg(role, text) {
        var div = document.createElement("div");
        div.className = "cb-msg " + role;
        div.textContent = text;
        body.appendChild(div);
        body.scrollTop = body.scrollHeight;
        return div;
    }

    function restoreMessages() {
        var list = loadHistory();
        if (!list.length) return;
        body.innerHTML = "";
        list.forEach(function (m) { appendMsg(m.role, m.text); });
        body.scrollTop = body.scrollHeight;
    }

    // ---------- 대화 초기화 ----------
    function resetConversation() {
        if (sending) return; // 응답 스트리밍 중에는 초기화 막기
        var ok = window.confirm("대화 내용을 모두 지우고 새로 시작할까요?");
        if (!ok) return;
        try { sessionStorage.removeItem(STORAGE_KEY); } catch (e) {}
        body.innerHTML = "";
        appendMsg("bot", INITIAL_GREETING);
        input.focus();
    }

    // ---------- 로그인 상태 변경 감지 (엣지케이스 방어) ----------
    // 팝업을 열어둔 채 메인 창에서 로그아웃/재로그인하면 이 창의 CHAT_TOKEN 이 낡는다.
    // 창이 다시 포커스될 때 opener(메인 창)의 chat-token meta 와 비교해서, 달라졌으면
    // 새로고침해 새 토큰으로 재초기화한다. opener 가 없거나(직접 접근/풀페이지),
    // 닫혔거나, meta 가 없는 페이지(member 계열)면 조용히 건너뛴다.
    window.addEventListener("focus", function () {
        try {
            if (!window.opener || window.opener.closed) return;
            var m = window.opener.document.querySelector('meta[name="chat-token"]');
            if (!m) return;
            var t = m.getAttribute("content") || "";
            if (t !== CHAT_TOKEN) window.location.reload();
        } catch (e) { /* 접근 불가 시 무시 */ }
    });

    // ---------- 전송 ----------
    function send(question) {
        question = (question || "").trim();
        if (!question || sending) return;
        sending = true;

        appendMsg("user", question);
        pushHistory("user", question);
        input.value = "";

        var botDiv  = appendMsg("bot", "");
        var botText = "";

        var payload = { question: question };
        if (CHAT_TOKEN) payload.chat_token = CHAT_TOKEN;
        // [멱등성] 요청 단위 UUID — 서버(Redis SETNX)가 같은 ID 의 재전송(네트워크
        // 재시도/중복 전송)을 5분간 차단한다. 미지원 브라우저는 생략(서버가 하위호환 통과).
        if (window.crypto && window.crypto.randomUUID) {
            payload.request_id = window.crypto.randomUUID();
        }

        fetch(BASE_URL + "/chat/stream", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        }).then(function (res) {
            if (!res.ok || !res.body) throw new Error("HTTP " + res.status);
            var reader  = res.body.getReader();
            var decoder = new TextDecoder("utf-8");
            var buffer  = "";

            function pump() {
                return reader.read().then(function (result) {
                    if (result.done) { finalize(); return; }
                    buffer += decoder.decode(result.value, { stream: true });
                    var blocks = buffer.split("\n\n");
                    buffer = blocks.pop();
                    blocks.forEach(handleBlock);
                    return pump();
                });
            }

            function handleBlock(block) {
                var event = "message", dataStr = "";
                block.split("\n").forEach(function (line) {
                    if (line.indexOf("event:") === 0) event    = line.slice(6).trim();
                    else if (line.indexOf("data:") === 0) dataStr += line.slice(5).trim();
                });
                if (!dataStr) return;
                var data;
                try { data = JSON.parse(dataStr); } catch (e) { return; }
                if (event === "chunk") {
                    botText += (data.text || "");
                    botDiv.textContent = botText;
                    body.scrollTop = body.scrollHeight;
                } else if (event === "error") {
                    botDiv.className   = "cb-msg error";
                    botText = data.message || "오류가 발생했습니다.";
                    botDiv.textContent = botText;
                }
            }

            function finalize() {
                pushHistory(botDiv.className.indexOf("error") >= 0 ? "error" : "bot",
                            botText || "(응답 없음)");
                sending = false;
            }
            return pump();
        }).catch(function () {
            botDiv.className   = "cb-msg error";
            botDiv.textContent = "서버에 연결할 수 없습니다. 잠시 후 다시 시도해주세요.";
            pushHistory("error", botDiv.textContent);
            sending = false;
        });
    }

    // ---------- 이벤트 바인딩 ----------
    sendBtn.addEventListener("click", function () { send(input.value); });
    input.addEventListener("keydown", function (e) {
        if (e.key === "Enter") { e.preventDefault(); send(input.value); }
    });
    if (quick) {
        quick.querySelectorAll("button").forEach(function (b) {
            b.addEventListener("click", function () { send(b.textContent); });
        });
    }
    if (resetBtn) resetBtn.addEventListener("click", resetConversation);

    // ---------- 초기화 ----------
    restoreMessages();
    if (guestNote) guestNote.style.display = CHAT_TOKEN ? "none" : "block";
    input.focus();

})();
