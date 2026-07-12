(function () {
    "use strict";

    function meta(name) {
        var el = document.querySelector('meta[name="' + name + '"]');
        return el ? (el.getAttribute("content") || "") : "";
    }

    var bubble       = document.getElementById("chatbot-bubble");
    var bubbleMirror = document.getElementById("chatbot-bubble-mirror");
    var panel     = document.getElementById("chatbot-panel");
    var closeBtn  = panel ? panel.querySelector(".cb-close") : null;
    var menuBtn   = panel ? panel.querySelector(".cb-menu") : null;
    var body      = document.getElementById("cb-body");
    var input     = document.getElementById("cb-input");
    var sendBtn   = document.getElementById("cb-send");
    var micBtn    = document.getElementById("cb-mic");
    var quick     = document.getElementById("cb-quick");
    var guestNote = document.getElementById("cb-guest-note");
    // [다중 세션] 대화 목록 사이드바(A안: 패널 안에서 접었다 펼치는 오버레이)
    var sessionsOverlay = document.getElementById("cb-sessions-overlay");
    var newChatBtn       = document.getElementById("cb-new-chat");
    var sessionsListEl   = document.getElementById("cb-sessions-list");

    if (!bubble || !panel) return;

    // 설정값은 헤더의 meta 태그가 정본. member 계열 페이지는 fragments/header 의
    // head(title)를 안 쓰기 때문에 meta 가 없을 수 있어, 챗봇 fragment 가 런처 버튼에
    // 같은 값을 data-* 로 실어 보낸다(폴백). 우선순위: meta > data-* > 로컬 기본값.
    var BASE_URL   = meta("fastapi-base-url") || bubble.getAttribute("data-fastapi-url") || "http://localhost:8000";
    var CHAT_TOKEN = meta("chat-token");
    if (!CHAT_TOKEN) CHAT_TOKEN = bubble.getAttribute("data-chat-token") || "";
    // [버그 수정 유지 - v13] 로그인 여부와 무관하게 고정된 키를 쓰면, 로그아웃해도 로그인 중
    // 대화가 sessionStorage 에 그대로 남아 계속 보이는 문제가 있었다. 더 나아가 같은
    // 탭에서 사용자 A 로그아웃 → 사용자 B 로그인 시 A 의 대화가 B 에게 노출될 수 있는
    // 프라이버시 문제이기도 했다. CHAT_TOKEN(로그인 시 실제 UUID, 게스트/로그아웃 시
    // 빈 문자열)으로 저장 키를 나눠 세션(로그인 상태)이 바뀌면 자동으로 별도 저장 공간을
    // 쓰게 한다.
    // [다중 세션] STORAGE_KEY(대화 내용 캐시)는 게스트 전용으로만 쓴다 — 로그인 회원은
    // 대화방이 여러 개라 대화 "내용"의 진실 소스가 서버(CHAT_SESSION/checkpointer)로
    // 바뀌었고, 클라이언트는 "현재 열려있는 대화방 ID"만 별도로 기억하면 된다.
    var STORAGE_KEY        = "shoppingmall_chat_history_" + CHAT_TOKEN;
    var ACTIVE_SESSION_KEY = "shoppingmall_chat_active_session_" + CHAT_TOKEN;
    var OPEN_KEY    = "shoppingmall_chat_open";
    var INITIAL_GREETING = "안녕하세요! 찾으시는 상품이나 궁금한 점을 편하게 물어보세요. 😊";

    var sending = false;
    // [다중 세션] 로그인 회원의 현재 활성 대화방 ID. null 이면 "새 대화"(아직 서버에
    // 메시지가 없어 세션이 안 만들어졌거나, 사용자가 새로 시작한 상태) → 다음 전송 시
    // 서버가 새로 만들어 응답(done 이벤트)의 session_id 로 알려준다.
    var activeSessionId = CHAT_TOKEN ? (sessionStorage.getItem(ACTIVE_SESSION_KEY) || null) : null;
    function setActiveSession(id) {
        activeSessionId = id || null;
        try {
            if (activeSessionId) sessionStorage.setItem(ACTIVE_SESSION_KEY, activeSessionId);
            else sessionStorage.removeItem(ACTIVE_SESSION_KEY);
        } catch (e) {}
    }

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

    // [상품 카드] SEMANTIC_SEARCH 응답에 딸려오는 sources(검색 근거 상품)를
    // 썸네일 + 상세 페이지 링크 카드로 렌더링한다. product_id 가 없으면(드묾)
    // 링크 없이 정보만 표시한다.
    function renderSourceCards(sources) {
        var wrap = document.createElement("div");
        wrap.className = "cb-sources";
        sources.forEach(function (s) {
            var card = document.createElement(s.product_id != null ? "a" : "div");
            card.className = "cb-source-card";
            if (s.product_id != null) card.href = "/product/detail?id=" + encodeURIComponent(s.product_id);

            var img = document.createElement("img");
            img.className = "cb-source-thumb";
            img.src = s.image_url || "";
            img.alt = s.product_name || "";
            img.onerror = function () { img.style.visibility = "hidden"; };
            card.appendChild(img);

            var info = document.createElement("div");
            info.className = "cb-source-info";
            var name = document.createElement("div");
            name.className = "cb-source-name";
            name.textContent = s.product_name || "";
            info.appendChild(name);
            if (s.price != null) {
                var price = document.createElement("div");
                price.className = "cb-source-price";
                price.textContent = Number(s.price).toLocaleString() + "원";
                info.appendChild(price);
            }
            card.appendChild(info);

            wrap.appendChild(card);
        });
        return wrap;
    }

    function restoreMessages() {
        var list = loadHistory();
        if (!list.length) return;
        body.innerHTML = "";
        list.forEach(function (m) { appendMsg(m.role, m.text); });
        body.scrollTop = body.scrollHeight;
    }

    // ---------- [다중 세션] 대화방 목록/생성/전환/삭제 (로그인 회원 전용) ----------
    function apiUrl(path) {
        var sep = path.indexOf("?") >= 0 ? "&" : "?";
        return BASE_URL + path + sep + "chat_token=" + encodeURIComponent(CHAT_TOKEN);
    }

    function renderSessionsList(sessions) {
        sessionsListEl.innerHTML = "";
        if (!sessions.length) {
            var empty = document.createElement("div");
            empty.className = "cb-sessions-empty";
            empty.textContent = "대화방이 없어요. 새 대화를 시작해보세요.";
            sessionsListEl.appendChild(empty);
            return;
        }
        sessions.forEach(function (s) {
            var item = document.createElement("div");
            item.className = "cb-session-item" + (s.session_id === activeSessionId ? " active" : "");

            var title = document.createElement("span");
            title.className = "cb-session-title";
            title.textContent = s.title;
            item.appendChild(title);

            var delBtn = document.createElement("button");
            delBtn.type = "button";
            delBtn.className = "cb-session-delete";
            delBtn.setAttribute("aria-label", "대화방 삭제");
            delBtn.textContent = "✕";
            item.appendChild(delBtn);

            item.addEventListener("click", function () { selectSession(s.session_id); });
            delBtn.addEventListener("click", function (e) {
                e.stopPropagation();
                if (!window.confirm("이 대화방을 삭제할까요?")) return;
                fetch(apiUrl("/chat/sessions/" + encodeURIComponent(s.session_id)), { method: "DELETE" })
                    .then(function () {
                        if (s.session_id === activeSessionId) {
                            setActiveSession(null);
                            body.innerHTML = "";
                            appendMsg("bot", INITIAL_GREETING);
                        }
                        refreshSessionsList();
                    })
                    .catch(function () { window.alert("삭제 중 오류가 발생했어요. 잠시 후 다시 시도해주세요."); });
            });

            sessionsListEl.appendChild(item);
        });
    }

    function refreshSessionsList() {
        if (!CHAT_TOKEN || !sessionsListEl) return;
        fetch(apiUrl("/chat/sessions"))
            .then(function (res) { if (!res.ok) throw new Error("HTTP " + res.status); return res.json(); })
            .then(function (data) { renderSessionsList(data.sessions || []); })
            .catch(function () {
                sessionsListEl.innerHTML = "";
                var err = document.createElement("div");
                err.className = "cb-sessions-empty";
                err.textContent = "대화방 목록을 불러오지 못했어요.";
                sessionsListEl.appendChild(err);
            });
    }

    function loadSessionMessages(sessionId) {
        body.innerHTML = "";
        fetch(apiUrl("/chat/sessions/" + encodeURIComponent(sessionId) + "/messages"))
            .then(function (res) { if (!res.ok) throw new Error("HTTP " + res.status); return res.json(); })
            .then(function (data) {
                var messages = data.messages || [];
                if (!messages.length) { appendMsg("bot", INITIAL_GREETING); return; }
                messages.forEach(function (m) {
                    appendMsg(m.role, m.text);
                    if (m.sources && m.sources.length) body.appendChild(renderSourceCards(m.sources));
                });
            })
            .catch(function () {
                appendMsg("error", "대화 내용을 불러오지 못했어요. 잠시 후 다시 시도해주세요.");
            });
    }

    function selectSession(sessionId) {
        setActiveSession(sessionId);
        loadSessionMessages(sessionId);
        closeSessionsOverlay();
        input.focus();
    }

    function openSessionsOverlay() {
        if (!sessionsOverlay) return;
        sessionsOverlay.classList.add("open");
        if (!CHAT_TOKEN) {
            sessionsListEl.innerHTML = "";
            var note = document.createElement("div");
            note.className = "cb-sessions-empty";
            note.textContent = "로그인하면 대화 목록을 저장하고 여러 대화를 이어나갈 수 있어요.";
            sessionsListEl.appendChild(note);
            return;
        }
        refreshSessionsList();
    }
    function closeSessionsOverlay() {
        if (sessionsOverlay) sessionsOverlay.classList.remove("open");
    }

    // ---------- 새 대화 ----------
    // 로그인 회원: 비파괴적 전환(ChatGPT의 "새 채팅"과 동일) — 기존 대화방은
    //   목록에 그대로 남고, 다음 메시지 전송 시 서버가 새 대화방을 만든다.
    // 게스트: 서버 저장이 없어 대화 내용이 클라이언트에만 있으므로, 지우면 복구 불가
    //   → 기존 "대화 초기화" 버튼과 동일하게 확인을 받는다.
    function startNewChat() {
        if (sending) return;
        if (CHAT_TOKEN) {
            setActiveSession(null);
            body.innerHTML = "";
            appendMsg("bot", INITIAL_GREETING);
            closeSessionsOverlay();
            input.focus();
            return;
        }
        if (!window.confirm("대화 내용을 모두 지우고 새로 시작할까요?")) return;
        try { sessionStorage.removeItem(STORAGE_KEY); } catch (e) {}
        body.innerHTML = "";
        appendMsg("bot", INITIAL_GREETING);
        closeSessionsOverlay();
        input.focus();
    }

    var bubbleHome = bubble.parentNode; // 더 이상 옮기지 않지만 참조는 유지 (호환용)

    // ---------- 패널 열기/닫기 ----------
    // [수정] 배경 스크롤 잠금 제거 — 챗봇을 열어둔 채로도 사이트를 자유롭게
    // 조작(클릭/스크롤)할 수 있게 한다(요청 반영). 위 CSS의 pointer-events 변경과 짝.
    // 버튼을 DOM에서 옮기지 않는다: 패널 안에는 처음부터 똑같이 생긴 "거울" 버튼이 고정
    // 배치돼 있어서 cb-inner가 슬라이드될 때 자연스럽게 같이 움직인다.
    // 바깥 버튼은 패널이 열려있는 동안만 페이드아웃 시켜서 거울 버튼과 겹치지 않게 한다.
    function openPanel(instant) {
        if (instant) {
            // 새로고침 등으로 이미 열려있던 상태를 복원할 때: 애니메이션 없이 즉시 반영
            panel.classList.add("cb-no-anim");
            bubble.classList.add("cb-no-anim", "is-hidden");
            panel.classList.add("open");

            // 강제 reflow로 위 상태를 확정시킨 뒤, 다음 프레임에 no-anim 해제
            // (이후 사용자가 여닫을 때는 다시 정상적으로 transition이 걸림)
            panel.offsetHeight;
            requestAnimationFrame(function () {
                panel.classList.remove("cb-no-anim");
                bubble.classList.remove("cb-no-anim");
            });

            sessionStorage.setItem(OPEN_KEY, "1");
            if (guestNote) guestNote.style.display = CHAT_TOKEN ? "none" : "block";
            return;
        }

        bubble.classList.add("is-hidden");

        // 강제 reflow 후 다음 프레임에 클래스 추가 -> 트랜지션이 새 프레임에서 확실히 시작되도록 보장
        panel.offsetHeight;
        requestAnimationFrame(function () {
            panel.classList.add("open");
        });

        sessionStorage.setItem(OPEN_KEY, "1");
        if (guestNote) guestNote.style.display = CHAT_TOKEN ? "none" : "block";

        // 모바일에서 input.focus()로 가상 키보드가 즉시 올라오면 viewport(100vh)가
        // 재계산되면서 트랜지션이 중간에 끊겨 "뚝" 나타나는 것처럼 보임.
        // 트랜지션(0.32s)이 끝난 뒤로 focus를 지연시킨다.
        setTimeout(function () {
            input.focus();
        }, 340);
    }
    function closePanel() {
        panel.classList.remove("open");
        sessionStorage.removeItem(OPEN_KEY);
        // 슬라이드 아웃 애니메이션이 끝난 뒤 바깥 버튼을 다시 보여줌
        setTimeout(function () {
            bubble.classList.remove("is-hidden");
        }, 320);
    }

    // 런처 클릭: 항상 인라인 패널 토글 (사이트에 종속된 패널 — 별도 창 없음)
    bubble.addEventListener("click", function () {
        panel.classList.contains("open") ? closePanel() : openPanel();
    });
    if (bubbleMirror) bubbleMirror.addEventListener("click", closePanel);
    if (closeBtn) closeBtn.addEventListener("click", closePanel);
    if (menuBtn) menuBtn.addEventListener("click", function () {
        sessionsOverlay.classList.contains("open") ? closeSessionsOverlay() : openSessionsOverlay();
    });
    if (newChatBtn) newChatBtn.addEventListener("click", startNewChat);

    // /chatForm 으로 가는 기존 링크(헤더 "AI 상담", 푸터 "1:1 AI 상담", 마이페이지
    // "AI 추천 기록")도 페이지 이동 대신 같은 인라인 패널을 열도록 통일한다.
    // (/chatForm 라우트 자체는 URL 직접 접근용 풀페이지 폴백으로 남아있음)
    document.addEventListener("click", function (e) {
        var a = e.target && e.target.closest ? e.target.closest('a[href$="/chatForm"]') : null;
        if (!a) return;
        e.preventDefault();
        openPanel();
    });

    // ---------- 전송 ----------
    function send(question) {
        question = (question || "").trim();
        if (!question || sending) return;
        sending = true;

        // [다중 세션] 로그인 회원은 서버(checkpointer, session_id 기준)가 대화 이력의
        // 진실 소스이므로 클라이언트 폴백 history 를 보낼 필요가 없다(항상 빈 배열).
        // 게스트는 서버에 영속 저장이 없으므로 기존처럼 STORAGE_KEY 캐시를 그대로 쓴다.
        // [버그 수정] 이번 질문을 pushHistory 로 추가하기 "전" 시점의 히스토리를 보내야
        // 지금 질문이 중복으로 안 들어간다.
        var priorHistory = CHAT_TOKEN ? [] : loadHistory();

        appendMsg("user", question);
        if (!CHAT_TOKEN) pushHistory("user", question);
        input.value = "";

        var botDiv  = appendMsg("bot", "");
        // [응답 대기 UI] 첫 청크가 오기 전까지 "멈춘 게 아니다"를 보여주는 점 3개
        // 애니메이션. botDiv.textContent 를 쓰는 순간(첫 chunk) 자동으로 지워진다.
        botDiv.innerHTML = '<span class="cb-typing"><span></span><span></span><span></span></span>';
        var botText = "";
        var lastSources = [];

        var payload = { question: question, history: priorHistory };
        if (CHAT_TOKEN) {
            payload.chat_token = CHAT_TOKEN;
            if (activeSessionId) payload.session_id = activeSessionId;
        }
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
                } else if (event === "done") {
                    // [다중 세션] session_id 미전송 요청이었다면 서버가 새로 만든 값이
                    // 여기로 온다 — 이후 전송부터 같은 대화방으로 이어가도록 저장한다.
                    if (CHAT_TOKEN && data.session_id) setActiveSession(data.session_id);
                    // [상품 카드] finalize() 에서 렌더링할 수 있게 보관해둔다.
                    lastSources = data.sources || [];
                }
            }

            function finalize() {
                if (!botText && botDiv.className.indexOf("error") < 0) {
                    botDiv.textContent = "(응답 없음)"; // 타이핑 점이 무한정 남지 않도록
                }
                if (!CHAT_TOKEN) {
                    pushHistory(botDiv.className.indexOf("error") >= 0 ? "error" : "bot",
                                botText || "(응답 없음)");
                }
                if (lastSources.length) {
                    body.appendChild(renderSourceCards(lastSources));
                    body.scrollTop = body.scrollHeight;
                }
                sending = false;
            }
            return pump();
        }).catch(function () {
            botDiv.className   = "cb-msg error";
            botDiv.textContent = "서버에 연결할 수 없습니다. 잠시 후 다시 시도해주세요.";
            if (!CHAT_TOKEN) pushHistory("error", botDiv.textContent);
            sending = false;
        });
    }

    // ---------- 음성 입력 (STT → 파이프라인 → TTS, /chat/voice) ----------
    var recording = false;
    var mediaRecorder = null;
    var audioChunks = [];

    function toggleRecording() {
        if (sending || !micBtn) return;
        if (recording) {
            mediaRecorder.stop(); // dataavailable/stop 핸들러에서 전송
            return;
        }
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            appendMsg("error", "이 브라우저에서는 음성 입력을 지원하지 않아요.");
            return;
        }
        navigator.mediaDevices.getUserMedia({ audio: true }).then(function (stream) {
            audioChunks = [];
            mediaRecorder = new MediaRecorder(stream);
            mediaRecorder.addEventListener("dataavailable", function (e) {
                if (e.data && e.data.size > 0) audioChunks.push(e.data);
            });
            mediaRecorder.addEventListener("stop", function () {
                stream.getTracks().forEach(function (t) { t.stop(); });
                recording = false;
                micBtn.classList.remove("recording");
                var blob = new Blob(audioChunks, { type: "audio/webm" });
                sendVoice(blob);
            });
            mediaRecorder.start();
            recording = true;
            micBtn.classList.add("recording");
        }).catch(function () {
            appendMsg("error", "마이크 사용 권한이 필요해요.");
        });
    }

    function sendVoice(blob) {
        if (sending) return;
        sending = true;

        var priorHistory = CHAT_TOKEN ? [] : loadHistory();

        var form = new FormData();
        form.append("file", blob, "voice.webm");
        form.append("history", JSON.stringify(priorHistory));
        if (CHAT_TOKEN) {
            form.append("chat_token", CHAT_TOKEN);
            if (activeSessionId) form.append("session_id", activeSessionId);
        }

        fetch(BASE_URL + "/chat/voice", { method: "POST", body: form })
            .then(function (res) {
                if (!res.ok) throw new Error("HTTP " + res.status);
                return res.json();
            })
            .then(function (data) {
                // [순서 수정] STT 결과(질문 텍스트)는 서버 응답이 와야 알 수 있어서,
                // 유저 버블도 봇 버블도 응답 도착 후 한번에 순서대로(유저→봇) 그린다.
                // (send()처럼 빈 봇 버블을 미리 만들어두는 건 스트리밍용 패턴인데,
                // /chat/voice는 스트리밍이 아니라 통째로 오는 응답이라 불필요했다.)
                appendMsg("user", data.question);
                appendMsg("bot", data.answer);
                if (CHAT_TOKEN) {
                    if (data.session_id) setActiveSession(data.session_id);
                } else {
                    pushHistory("user", data.question);
                    pushHistory("bot", data.answer);
                }
                if (data.audio_base64) {
                    var audio = new Audio("data:audio/mpeg;base64," + data.audio_base64);
                    audio.play().catch(function () {}); // 자동재생 차단은 무시(텍스트 답변은 이미 표시됨)
                }
                sending = false;
            })
            .catch(function () {
                appendMsg("error", "음성 처리 중 오류가 발생했어요. 잠시 후 다시 시도해 주세요.");
                if (!CHAT_TOKEN) pushHistory("error", "음성 처리 중 오류가 발생했어요. 잠시 후 다시 시도해 주세요.");
                sending = false;
            });
    }

    // ---------- 이벤트 바인딩 ----------
    sendBtn.addEventListener("click", function () { send(input.value); });
    if (micBtn) micBtn.addEventListener("click", toggleRecording);
    input.addEventListener("keydown", function (e) {
        if (e.key === "Enter") { e.preventDefault(); send(input.value); }
    });
    if (quick) {
        quick.querySelectorAll("button").forEach(function (b) {
            b.addEventListener("click", function () { openPanel(); send(b.textContent); });
        });
    }

    // ---------- 초기화 ----------
    // [버그 수정] 로그아웃 리다이렉트(redirect:/main?logout=true)에 이미 실려오는
    // 신호를 이용해, 로그아웃 직후엔 챗봇 대화 내역을 전부 초기화한다.
    // (CHAT_TOKEN 별로 저장 키가 나뉘어 있어도, 이전에 게스트로 쓰던 대화가
    // 로그아웃 후 그대로 남아있는 것처럼 보이는 문제 방지)
    if (new URLSearchParams(window.location.search).get("logout") === "true") {
        Object.keys(sessionStorage)
            .filter(function (k) {
                return k.indexOf("shoppingmall_chat_history_") === 0 ||
                       k.indexOf("shoppingmall_chat_active_session_") === 0;
            })
            .forEach(function (k) { sessionStorage.removeItem(k); });
        sessionStorage.removeItem(OPEN_KEY);
    }

    // [다중 세션] 로그인 회원: 활성 대화방이 있으면 서버에서 이어서 불러오고,
    // 없으면(최초 접속 등) 항상 빈 "새 대화" 상태로 시작한다(기본 인사만 표시,
    // 이전 대화는 사이드바에서 직접 선택해야 봄). 게스트는 기존 클라이언트 캐시 그대로.
    if (CHAT_TOKEN) {
        if (activeSessionId) loadSessionMessages(activeSessionId);
    } else {
        restoreMessages();
    }

    // 패널이 열린 채로 다른 페이지로 이동했다면, 새 페이지 로드 시 애니메이션 없이
    // 즉시 다시 열어 대화가 끊기지 않는 것처럼 보이게 한다.
    if (sessionStorage.getItem(OPEN_KEY) === "1") {
        openPanel(true);
    }

})();
