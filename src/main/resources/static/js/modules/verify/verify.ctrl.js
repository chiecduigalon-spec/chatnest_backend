import { BACKEND_BASE } from "../../api/config.js";

/*
 * Màn hình nhập mã xác thực email (hiện đè lên trang).
 *
 * Tự động hiện khi:
 *  - đăng ký thành công (POST /api/auth/register trả 2xx), hoặc
 *  - đăng nhập bị từ chối vì chưa xác thực (POST /api/auth/login trả 403 EMAIL_NOT_VERIFIED).
 * Việc này dùng một "móc" bọc quanh window.fetch nên KHÔNG cần sửa auth.ctrl.js.
 * Cũng có thể gọi tay: openVerifyEmail(username, email).
 *
 * Khi xác thực xong, phát sự kiện document "app:email-verified" với detail { username }.
 */

const RESEND_SECONDS = 60;
const STYLE_ID = "verify-style";

let overlay = null;
let countdownTimer = null;
let current = { username: "" };

const nativeFetch = window.fetch.bind(window);

function injectStyle() {
  if (document.getElementById(STYLE_ID)) return;
  const style = document.createElement("style");
  style.id = STYLE_ID;
  style.textContent = `
    .verify-overlay { position: fixed; inset: 0; z-index: 9999; display: grid; place-items: center;
      background: rgba(0, 0, 0, .65); }
    .verify-card { width: min(420px, 92vw); padding: 24px; border-radius: 14px;
      color: var(--color-text-white, #fff); background: var(--color-bg-card-surface, #1f1f33);
      border: 1px solid var(--color-border-dark, #33334d); }
    .verify-card h2 { margin: 0 0 8px; font-size: 20px; }
    .verify-card p { margin: 0 0 12px; line-height: 1.5; }
    .verify-note { color: var(--color-text-muted, #9a9ab5); font-size: 12px; }
    .verify-code { width: 100%; padding: 12px; margin: 4px 0 8px; border-radius: 8px; text-align: center;
      font-size: 26px; letter-spacing: 10px; color: inherit; background: rgba(255, 255, 255, .06);
      border: 1px solid var(--color-border-dark, #33334d); }
    .verify-msg { min-height: 20px; font-size: 13px; }
    .verify-msg.error { color: #ff6b6b; }
    .verify-msg.ok { color: #4cd37b; }
    .verify-actions { display: flex; gap: 8px; margin-top: 8px; flex-wrap: wrap; }
    .verify-actions button { flex: 1 1 auto; padding: 10px 14px; border: 0; border-radius: 8px; cursor: pointer;
      color: #fff; background: var(--color-primary, #6366f1); }
    .verify-actions button.secondary { background: rgba(255, 255, 255, .12); }
    .verify-actions button:disabled { opacity: .5; cursor: not-allowed; }
  `;
  document.head.appendChild(style);
}

function maskEmail(email) {
  if (!email) return "";
  const at = email.indexOf("@");
  if (at < 0) return "***";
  return (at <= 1 ? "***" : email[0] + "***") + email.slice(at);
}

async function post(path, body) {
  const res = await nativeFetch(`${BACKEND_BASE}/api/auth/email/${path}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const error = new Error(data.message || "Có lỗi xảy ra, hãy thử lại");
    error.code = data.code;
    throw error;
  }
  return data;
}

function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  Object.assign(node, props);
  node.append(...children);
  return node;
}

function setMsg(text, ok = false) {
  const msg = document.getElementById("verify-msg");
  if (!msg) return;
  msg.textContent = text || "";
  msg.className = "verify-msg " + (text ? (ok ? "ok" : "error") : "");
}

function startCountdown(seconds) {
  const button = document.getElementById("verify-resend");
  if (!button) return;
  clearInterval(countdownTimer);
  let left = seconds;
  const tick = () => {
    if (!document.getElementById("verify-resend")) { clearInterval(countdownTimer); return; }
    if (left <= 0) {
      button.disabled = false;
      button.textContent = "Gửi lại mã";
      clearInterval(countdownTimer);
      return;
    }
    button.disabled = true;
    button.textContent = `Gửi lại mã (${left}s)`;
    left -= 1;
  };
  tick();
  countdownTimer = setInterval(tick, 1000);
}

export function closeVerify() {
  clearInterval(countdownTimer);
  if (overlay) { overlay.remove(); overlay = null; }
}

export function openVerifyEmail(username, email, serverNote) {
  if (!username) return;
  injectStyle();
  closeVerify();
  current = { username };

  const info = el("p", {},
    serverNote
      ? serverNote
      : (email ? `Chúng tôi đã gửi mã 6 số tới ${maskEmail(email)}.` : "Chúng tôi đã gửi mã 6 số tới email của bạn."));

  const input = el("input", {
    id: "verify-code", className: "verify-code", type: "text", inputMode: "numeric",
    maxLength: 6, placeholder: "••••••", autocomplete: "one-time-code",
  });
  input.setAttribute("aria-label", "Mã xác thực 6 số");
  input.addEventListener("input", () => { input.value = input.value.replace(/\D/g, "").slice(0, 6); });

  const msg = el("p", { id: "verify-msg", className: "verify-msg" });
  msg.setAttribute("role", "status");

  const submit = el("button", { type: "submit" }, "Xác nhận");
  const resend = el("button", { id: "verify-resend", type: "button", className: "secondary" }, "Gửi lại mã");
  const close = el("button", { type: "button", className: "secondary" }, "Đóng");

  const form = el("form", {},
    info, input, msg,
    el("div", { className: "verify-actions" }, submit, resend, close),
    el("p", { className: "verify-note" },
      "Mã có hiệu lực 10 phút. Không thấy thư? Hãy kiểm tra mục Spam. " +
      "Đang chạy thử và chưa cấu hình email? Mã được in trong Terminal của backend."));

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const code = input.value.trim();
    if (code.length !== 6) return setMsg("Hãy nhập đủ 6 chữ số");
    submit.disabled = true;
    try {
      await post("verify", { username: current.username, code });
      setMsg("Xác thực thành công! Bạn có thể đăng nhập.", true);
      document.dispatchEvent(new CustomEvent("app:email-verified", { detail: { username: current.username } }));
      setTimeout(closeVerify, 1500);
    } catch (error) {
      setMsg(error.message);
      submit.disabled = false;
      input.select();
    }
  });

  resend.addEventListener("click", async () => {
    resend.disabled = true;
    try {
      await post("resend", { username: current.username });
      setMsg("Đã gửi mã mới, hãy kiểm tra email.", true);
      startCountdown(RESEND_SECONDS);
    } catch (error) {
      setMsg(error.message);
      startCountdown(error.code === "RESEND_TOO_SOON" ? 15 : 5);
    }
  });

  close.addEventListener("click", closeVerify);

  const card = el("div", { className: "verify-card" }, el("h2", {}, "Xác thực email"), form);
  overlay = el("div", { className: "verify-overlay" }, card);
  overlay.setAttribute("role", "dialog");
  overlay.setAttribute("aria-modal", "true");
  overlay.addEventListener("keydown", (event) => { if (event.key === "Escape") closeVerify(); });
  document.body.appendChild(overlay);

  startCountdown(RESEND_SECONDS);   // mã vừa được gửi, đợi 60 giây mới cho gửi lại
  input.focus();
}

// Bọc window.fetch để tự mở màn hình xác thực sau đăng ký / khi đăng nhập bị từ chối
function installFetchHook() {
  if (window.__verifyFetchHook) return;
  window.__verifyFetchHook = true;
  window.fetch = async (input, init) => {
    const response = await nativeFetch(input, init);
    try {
      const url = (typeof input === "string" ? input : (input && input.url) || "").split("?")[0];
      const method = String((init && init.method) || (input && input.method) || "GET").toUpperCase();
      if (method === "POST" && init && typeof init.body === "string") {
        if (/\/api\/auth\/register\/?$/.test(url) && response.ok) {
          const sent = JSON.parse(init.body);
          openVerifyEmail(sent.username, sent.email);
        } else if (/\/api\/auth\/login\/?$/.test(url) && response.status === 403) {
          const data = await response.clone().json().catch(() => ({}));
          if (data.code === "EMAIL_NOT_VERIFIED") {
            const sent = JSON.parse(init.body);
            openVerifyEmail(sent.username, null, data.message);
          }
        }
      }
    } catch (error) {
      /* lỗi của phần xác thực không được làm hỏng request gốc */
    }
    return response;
  };
}

export function initVerifyController() {
  installFetchHook();
}
