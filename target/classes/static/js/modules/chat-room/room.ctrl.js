import { WS_BASE, BACKEND_BASE, API_BASE } from "../../api/config.js";
import { renderRoomView } from "./room.view.js";

const MAX_UPLOAD = 10 * 1024 * 1024; // phải khớp app.upload.max-bytes ở backend

let initialized = false;
let ws = null, me = "", leaving = false, currentRoomId = "";
let pingTimer, typingTimer, lastTyping = 0;
let stickersLoaded = false;

const $ = (id) => document.getElementById(id);
const navigate = (view) =>
  document.dispatchEvent(new CustomEvent("app:navigate", { detail: { view } }));

function setStatus(text, ok) {
  const s = $("chat-status");
  if (s) { s.textContent = text; s.className = "badge " + (ok ? "ok" : "warn"); }
}

/* ---------- dựng khung một tin nhắn ---------- */

function makeMessage(cls, sender, extraClass) {
  const message = document.createElement("article");
  message.className = (cls === "mine" ? "message message--outgoing" : "message") +
                      (extraClass ? " " + extraClass : "");
  const meta = document.createElement("div");
  meta.className = "message__meta";
  meta.textContent = sender || "Hệ thống";
  message.appendChild(meta);
  return message;
}

function pushMessage(message) {
  const box = $("chat-messages");
  if (!box) return;
  box.appendChild(message);
  box.scrollTop = box.scrollHeight;
}

function addLine(text, cls, sender) {
  const message = makeMessage(cls, sender);
  const body = document.createElement("p");
  body.className = "message__body";
  body.textContent = text;
  message.appendChild(body);
  pushMessage(message);
}

/* ===== STICKER ===== */

// name là tên sticker, ví dụ "buon" -> /stickers/buon.png
function addSticker(name, cls, sender) {
  const message = makeMessage(cls, sender, "message--sticker");
  const img = document.createElement("img");
  img.className = "message__sticker";
  img.src = `${BACKEND_BASE}/stickers/${encodeURIComponent(name)}.png`;
  img.alt = name;
  message.appendChild(img);
  pushMessage(message);
}

async function loadStickers() {
  const panel = $("sticker-panel");
  if (!panel || stickersLoaded) return;
  try {
    const res = await fetch(`${BACKEND_BASE}/api/stickers`);
    if (!res.ok) throw new Error("HTTP " + res.status);
    const list = await res.json();
    panel.replaceChildren();
    list.forEach((s) => {
      const img = document.createElement("img");
      img.className = "sticker-panel__item";
      img.src = `${BACKEND_BASE}${s.url}`;
      img.alt = s.name;
      img.dataset.sticker = s.name;
      img.tabIndex = 0;
      panel.appendChild(img);
    });
    stickersLoaded = true;
  } catch (err) {
    panel.textContent = "Không tải được sticker.";
  }
}

async function toggleStickerPanel() {
  const panel = $("sticker-panel");
  if (!panel) return;
  panel.hidden = !panel.hidden;
  if (!panel.hidden) await loadStickers();
}

function sendSticker(name) {
  if (ws?.readyState !== WebSocket.OPEN) return;
  ws.send(JSON.stringify({ type: "STICKER", content: name }));
  const panel = $("sticker-panel");
  if (panel) panel.hidden = true;
}

/* ===== ẢNH VÀ FILE ===== */

function formatSize(bytes) {
  const n = Number(bytes) || 0;
  if (n < 1024) return n + " B";
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + " KB";
  return (n / 1024 / 1024).toFixed(1) + " MB";
}

// content là chuỗi JSON {"id","name","size"} do server tạo
function addAttachment(type, content, cls, sender) {
  let info;
  try { info = JSON.parse(content); } catch { return; }
  if (!info || !info.id) return;

  const url = `${BACKEND_BASE}/api/files/${encodeURIComponent(info.id)}`;
  const message = makeMessage(cls, sender, type === "IMAGE" ? "message--image" : "");

  if (type === "IMAGE") {
    const link = document.createElement("a");
    link.href = url;
    link.target = "_blank";
    link.rel = "noopener";
    const img = document.createElement("img");
    img.className = "message__image";
    img.src = url;
    img.alt = info.name || "Hình ảnh";
    img.loading = "lazy";
    img.onload = () => { const box = $("chat-messages"); if (box) box.scrollTop = box.scrollHeight; };
    link.appendChild(img);
    message.appendChild(link);
  } else {
    const link = document.createElement("a");
    link.className = "message__file";
    link.href = url;
    link.rel = "noopener";
    link.download = info.name || "";
    const icon = document.createElement("span");
    icon.className = "message__file-icon";
    icon.textContent = "📄";
    const text = document.createElement("span");
    text.className = "message__file-info";
    const name = document.createElement("span");
    name.className = "message__file-name";
    name.textContent = info.name || "file";
    const size = document.createElement("span");
    size.className = "message__file-size";
    size.textContent = formatSize(info.size);
    text.append(name, size);
    link.append(icon, text);
    message.appendChild(link);
  }
  pushMessage(message);
}

// Bước 1: upload bằng HTTP. Bước 2: báo cho cả phòng qua WebSocket bằng ID file.
async function uploadAndSend(file) {
  if (!file) return;
  if (ws?.readyState !== WebSocket.OPEN) {
    addLine("Chưa kết nối, không thể gửi file.", "error");
    return;
  }
  if (file.size > MAX_UPLOAD) {
    addLine(`File quá lớn, tối đa ${MAX_UPLOAD / 1024 / 1024} MB.`, "error");
    return;
  }
  setStatus("Đang tải lên...", false);
  try {
    const body = new FormData();
    body.append("file", file);
    body.append("nickname", me);      // gửi trong form để không gây preflight CORS
    const res = await fetch(
      `${BACKEND_BASE}/api/rooms/${encodeURIComponent(currentRoomId)}/files`,
      { method: "POST", body });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error(data.message || "Tải lên thất bại");
    if (ws?.readyState === WebSocket.OPEN) {
      ws.send(JSON.stringify({ type: data.kind, content: data.id }));
    }
  } catch (err) {
    addLine(err.message || "Tải lên thất bại", "error");
  } finally {
    if (ws?.readyState === WebSocket.OPEN) setStatus("Đã kết nối", true);
  }
}

/* ===== LỊCH SỬ TIN NHẮN ===== */

// Vẽ một tin (dùng chung cho tin mới và lịch sử)
function renderChatItem(m) {
  const cls = m.sender === me ? "mine" : "";
  switch (m.type) {
    case "CHAT_MESSAGE": addLine(m.content, cls, m.sender); break;
    case "STICKER": addSticker(m.content, cls, m.sender); break;
    case "IMAGE":
    case "FILE": addAttachment(m.type, m.content, cls, m.sender); break;
  }
}

// async function loadHistory(roomId) {
//   try {
//     const res = await fetch(`${BACKEND_BASE}/api/rooms/${encodeURIComponent(roomId)}/messages?limit=50`);
//     if (!res.ok) return;
//     const list = await res.json();
//     list.forEach(renderChatItem);
//   } catch (err) {
//     /* không có lịch sử thì bỏ qua, vẫn chat bình thường */
//   }
// }

async function loadHistory(roomId, limit = 50) {
  try {
    const token = localStorage.getItem("token"); // đổi key nếu bạn lưu token bằng tên khác
    const res = await fetch(`${API_BASE}/api/rooms/${encodeURIComponent(roomId)}/messages?limit=${limit}`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    });
    if (!res.ok) return;

    const list = await res.json();
    // Nếu DB trả mới nhất lên đầu thì đảo lại: list.reverse();
    list.forEach((m) => {
      const sender = m.nickname || m.sender;
      if (m.type === "CHAT_MESSAGE") {
        addLine(m.content, sender === me ? "mine" : "", sender);
      } else if (m.type === "STICKER") {
        addSticker(sender, m.stickerId, m.file);
      }
    });
  } catch (err) {
    console.error("Không tải được lịch sử tin nhắn:", err);
  }
}

/* ===== THÀNH VIÊN, KẾT NỐI ===== */

function renderUsers(users) {
  const ul = $("chat-users");
  if (!ul) return;
  ul.replaceChildren();
  (users || []).forEach((u) => {
    const li = document.createElement("li");
    li.className = "participant";
    const status = document.createElement("span");
    status.className = "participant__status";
    status.setAttribute("aria-label", "Đang hoạt động");
    const avatar = document.createElement("span");
    avatar.className = "participant__avatar";
    avatar.textContent = String(u || "").trim().charAt(0).toUpperCase();
    const name = document.createElement("span");
    name.textContent = u;
    li.append(status, avatar, name);
    ul.appendChild(li);
  });
}

function cleanup() {
  clearInterval(pingTimer);
  clearTimeout(typingTimer);
  if (ws) { ws.onclose = null; ws.close(); ws = null; }
}

function connect(session) {
  me = session.nickname;
  leaving = false;
  const url = `${WS_BASE}/ws/rooms/${encodeURIComponent(session.roomId)}` +
              `?ticket=${encodeURIComponent(session.ticket)}`;
  ws = new WebSocket(url);

  ws.onopen = () => {
    setStatus("Đã kết nối", true);
    sessionStorage.removeItem("chat_session");
    pingTimer = setInterval(() => {
      if (ws?.readyState === WebSocket.OPEN) ws.send(JSON.stringify({ type: "PING" }));
    }, 30000);
  };

  ws.onmessage = (e) => {
    let m;
    try { m = JSON.parse(e.data); } catch { return; }
    switch (m.type) {
      case "CHAT_MESSAGE":
      case "STICKER":
      case "IMAGE":
      case "FILE":
        renderChatItem(m); break;
      case "USER_JOINED":
        addLine(m.sender + " đã vào phòng", "sys"); renderUsers(m.users); break;
      case "USER_LEFT":
        addLine(m.sender + " đã rời phòng", "sys"); renderUsers(m.users); break;
      case "TYPING": {
        const t = $("chat-typing");
        if (t) t.textContent = m.sender + " đang nhập...";
        clearTimeout(typingTimer);
        typingTimer = setTimeout(() => { const x = $("chat-typing"); if (x) x.textContent = ""; }, 2000);
        break;
      }
      case "ERROR":
        addLine(m.content, "error"); break;
    }
  };

  ws.onclose = () => {
    setStatus("Mất kết nối", false);
    if (!leaving) addLine("Mất kết nối. Hãy quay lại sảnh và vào lại phòng.", "error");
  };
}

function handleNavigation(event) {
  const d = event.detail;
  if (!d) return;
  if (d.view !== "room") { if (d.phase === "render") cleanup(); return; }
  if (d.phase !== "render") return;

  const session = JSON.parse(sessionStorage.getItem("chat_session") || "null");
  const mount = $("mount-main");
  if (!mount) throw new Error("Missing #mount-main mount.");
  if (!session || Date.now() - session.at > 30000) {
    sessionStorage.removeItem("chat_session");
    return navigate("lobby");
  }
  cleanup();
  currentRoomId = session.roomId;
  me = session.nickname;
  stickersLoaded = false;
  mount.innerHTML = renderRoomView(session.roomName, session.roomId);
  // Tải lịch sử trước rồi mới kết nối WebSocket, để tin cũ nằm phía trên tin mới
  loadHistory(session.roomId).finally(() => connect(session));
}

function handleClick(event) {
  const stickerItem = event.target.closest("[data-sticker]");
  if (stickerItem) {
    sendSticker(stickerItem.dataset.sticker);
    return;
  }
  if (event.target.closest('[data-room-op="sticker"]')) {
    toggleStickerPanel();
  } else if (event.target.closest('[data-room-op="attach"]')) {
    $("chat-file")?.click();
  } else if (event.target.closest('[data-room-op="leave"]')) {
    leaving = true;
    cleanup();
    navigate("lobby");
  } else if (event.target.closest('[data-room-op="copy"]')) {
    navigator.clipboard?.writeText(currentRoomId)
      .then(() => addLine("Đã sao chép mã phòng: " + currentRoomId, "sys"))
      .catch(() => addLine("Không thể sao chép mã phòng.", "error"));
  }
}

function handleChange(event) {
  if (event.target.id !== "chat-file") return;
  const file = event.target.files && event.target.files[0];
  event.target.value = "";          // cho phép chọn lại cùng một file
  uploadAndSend(file);
}

function handleSubmit(event) {
  const form = event.target.closest("[data-room-form]");
  if (!form) return;
  event.preventDefault();
  const input = $("chat-input");
  const text = input.value.trim();
  if (!text || ws?.readyState !== WebSocket.OPEN) return;
  ws.send(JSON.stringify({ type: "CHAT_MESSAGE", content: text }));
  input.value = "";
}

function handleInput(event) {
  if (event.target.id !== "chat-input") return;
  const now = Date.now();
  if (ws?.readyState === WebSocket.OPEN && now - lastTyping > 1500) {
    ws.send(JSON.stringify({ type: "TYPING" }));
    lastTyping = now;
  }
}

export function initRoomController() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  document.addEventListener("click", handleClick);
  document.addEventListener("change", handleChange);
  document.addEventListener("submit", handleSubmit);
  document.addEventListener("input", handleInput);
}
