let idChecked = false;
let emailVerified = false;

// 제출 전 검증 (회원가입 2단계 가입하기)
function validate() {
    const id = document.getElementById("id").value.trim();
    const pwd = document.getElementById("pwd").value.trim();
    const name = document.getElementById("name").value.trim();
    const email = document.getElementById("email").value.trim();
    const phone = document.getElementById("phone").value.trim();
    const birthDate = document.getElementById("birthDate").value.trim();
    const postcode = document.getElementById("postcode").value.trim();
    const addr1 = document.getElementById("addr1").value.trim();
    const addr2 = document.getElementById("addr2").value.trim();
    const gender = document.querySelector("input[name=gender]:checked");

    if (!id || !pwd || !name || !email || !phone || !birthDate || !addr1 || !addr2 || !gender) {
        alert("모든 항목을 입력해주세요.");
        return false;
    }
    if (!idChecked) { alert("아이디 중복확인을 해주세요."); return false; }
    if (!emailVerified) { alert("이메일 인증을 완료해주세요."); return false; }

    // 주소 3칸 → 하나의 address 로 합치기
    document.getElementById("address").value =
        "[" + postcode + "] " + addr1 + " " + addr2;

    return true;
}

// 약관 전체 동의 토글
function toggleAll(cb) {
    document.querySelectorAll(".agree").forEach(el => el.checked = cb.checked);
}

// 개별 약관 변경 시 전체동의 동기화
function syncAll() {
    const all = document.querySelectorAll(".agree");
    const allChecked = Array.from(all).every(el => el.checked);
    const allBox = document.getElementById("agreeAll");
    if (allBox) allBox.checked = allChecked;
}

// 아이디 중복 확인
function idCheck() {
    const id = document.getElementById("id").value;
    if (id === "") { alert("아이디를 입력해주세요."); return; }
    fetch("/idCheck?id=" + id)
        .then(res => res.json())
        .then(data => {
            const msg = document.getElementById("idMsg");
            if (data) {
                msg.className = "check-msg unavailable";
                msg.innerText = "이미 사용 중인 아이디입니다.";
                idChecked = false;
            } else {
                msg.className = "check-msg available";
                msg.innerText = "사용 가능한 아이디입니다.";
                idChecked = true;
            }
        });
}

// 이메일 인증번호 발송
function sendCode() {
    const email = document.getElementById("email").value;
    if (email === "") { alert("이메일을 입력해주세요."); return; }

    fetch("/sendCode", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: "email=" + encodeURIComponent(email)
    })
    .then(res => res.text())
    .then(data => {
        const msg = document.getElementById("emailMsg");
        if (data === "ok") {
            msg.className = "check-msg available";
            msg.innerText = "인증번호가 발송되었습니다. 3분 안에 입력해주세요.";
        } else {
            msg.className = "check-msg unavailable";
            msg.innerText = "발송에 실패했습니다. 이메일을 확인해주세요.";
        }
    });
}

// 이메일 인증번호 확인
function verifyCode() {
    const email = document.getElementById("email").value;
    const code = document.getElementById("authcode").value;
    if (code === "") { alert("인증번호를 입력해주세요."); return; }

    fetch("/verifyCode?email=" + encodeURIComponent(email) + "&code=" + code)
        .then(res => res.json())
        .then(data => {
            const msg = document.getElementById("emailMsg");
            if (data) {
                msg.className = "check-msg available";
                msg.innerText = "인증이 완료되었습니다.";
                emailVerified = true;
            } else {
                msg.className = "check-msg unavailable";
                msg.innerText = "인증번호가 틀렸거나 만료되었습니다.";
                emailVerified = false;
            }
        });
}

// 주소 검색 (회원가입 — 우편번호/기본주소 분리 입력)
function searchAddr() {
    new daum.Postcode({
        oncomplete: function(data) {
            document.getElementById("postcode").value = data.zonecode;
            document.getElementById("addr1").value = data.roadAddress;
            document.getElementById("addr2").focus();
        }
    }).open();
}

// 주소 검색 (마이페이지 — 단일 주소칸에 합쳐서 채움)
function searchAddrSingle() {
    new daum.Postcode({
        oncomplete: function(data) {
            document.getElementById("address").value =
                "[" + data.zonecode + "] " + data.roadAddress + " ";
            document.getElementById("address").focus();
        }
    }).open();
}