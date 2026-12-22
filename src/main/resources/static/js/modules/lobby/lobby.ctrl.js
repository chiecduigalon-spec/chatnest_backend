import { getState } from "../../core/state.js";
import { lobbyActions } from "./lobby.data.js";
import { renderLobby, renderModal } from "./lobby.view.js";
import { listRooms, createRoom, joinRoom } from "../../api/api-client.js";
import { BACKEND_BASE } from "../../api/config.js";

let initialized = false;
let refreshTimer = null;

const $ = (id) => document.getElementById(id);

function showMsg(text, isError = true) {
  const el = $("modal-msg");
  if (!el) return;
  el.textContent = text;            // textContent: chống XSS
  el.className = "msg " + (isError ? "error" : "ok");
}

function closeModal() {
  clearInterval(refreshTimer);
  const root = $("modal-root");
  if (root) root.innerHTML = "";
}

// Thêm nút "Ghép ngẫu nhiên ngay" phía trên danh sách phòng của cửa sổ Phòng ngẫu nhiên
function addRandomButton() {
  const list = $("room-list");
  if (!list || $("random-join-btn")) return;
  const btn = document.createElement("button");
  btn.id = "random-join-btn";
  btn.className = "button";
  btn.type = "button";
  btn.dataset.op = "random-join";
  btn.textContent = "🎲 Ghép ngẫu nhiên ngay";
  list.before(btn);
}

function openModal(name) {
  const root = $("modal-root");
  if (!root) return;
  root.innerHTML = renderModal(name);
  if (name === "random-rooms") addRandomButton();
  if (name === "random-rooms" || name === "join-room") loadRooms(name);
  if (name === "join-room" || name === "random-rooms") {
    clearInterval(refreshTimer);
    refreshTimer = setInterval(() => loadRooms(name), 10000);
  }
}

// Vé sống 30 giây, dùng một lần. Lưu cho màn hình phòng chat đọc.
function enterRoom(roomId, ticket, nickname, roomName) {
  sessionStorage.setItem("chat_session", JSON.stringify({ roomId, ticket, nickname, roomName, at: Date.now() }));
  closeModal();
  document.dispatchEvent(new CustomEvent("app:navigate", { detail: { view: "room" } }));
}

async function loadRooms(mode) {
  const box = $("room-list");
  if (!box) return;
  try {
    let rooms = await listRooms();
    if (mode === "random-rooms") {
      rooms = rooms.filter((r) => r.currentSize < r.maxSize && !r.hasPassword);
      rooms = rooms.sort(() => Math.random() - 0.5).slice(0, 5);
    }
    box.replaceChildren();
    if (rooms.length === 0) {
      box.textContent = "Chưa có phòng phù hợp.";
      return;
    }
    for (const r of rooms) {
      const item = document.createElement("div");
      item.className = "room-item";
      const info = document.createElement("span");
      info.textContent = `${r.name} (${r.currentSize}/${r.maxSize})` +
        (r.hasPassword ? " 🔒" : "") + ` · ${r.ownerNickname}`;
      const btn = document.createElement("button");
      btn.className = "button";
      btn.type = "button";
      btn.textContent = "Vào";
      btn.addEventListener("click", () => onJoin(r));
      item.append(info, btn);
      box.appendChild(item);
    }
  } catch (e) {
    showMsg(e.message);
  }
}

async function onJoin(room) {
  const nick = $("join-nick")?.value.trim();
  if (!nick) return showMsg("Hãy nhập nickname trước khi vào phòng");
  let pass = null;
  if (room.hasPassword) {
    pass = prompt("Phòng này có mật khẩu, nhập mật khẩu:");
    if (pass === null) return;
  }
  try {
    const res = await joinRoom(room.id, nick, pass);
    enterRoom(room.id, res.ticket, nick, room.name);
  } catch (e) {
    showMsg(e.message);
  }
}

// Ghép phòng ngẫu nhiên: backend chọn phòng công khai còn chỗ (POST /api/rooms/random),
// rồi vào phòng đó. Nếu phòng vừa bị đầy, thử lại với phòng khác (tối đa 3 lần).
async function onRandomJoin() {
  let nick = $("join-nick")?.value.trim();
  if (!nick) nick = (prompt("Nhập nickname của bạn:") || "").trim();
  if (!nick) return showMsg("Hãy nhập nickname trước khi ghép phòng");

  let lastError = "Chưa có phòng trống, hãy tạo phòng mới";
  for (let attempt = 0; attempt < 3; attempt++) {
    try {
      const res = await fetch(`${BACKEND_BASE}/api/rooms/random`, { method: "POST" });
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || lastError);
      const joined = await joinRoom(data.roomId, nick, null);
      return enterRoom(data.roomId, joined.ticket, nick, data.name);
    } catch (e) {
      lastError = e.message || lastError;
    }
  }
  showMsg(lastError);
}

async function onCreate() {
  const name = $("new-name").value.trim();
  const nick = $("new-nick").value.trim();
  const pass = $("new-pass").value;
  if (!name || !nick) return showMsg("Nhập tên phòng và nickname");
  try {
    const room = await createRoom(name, nick, Number($("new-max").value) || null, pass);
    const res = await joinRoom(room.id, nick, pass);   // người tạo vào luôn
    enterRoom(room.id, res.ticket, nick, room.name);
  } catch (e) {
    showMsg(e.message);
  }
}

async function onJoinById() {
  const id = $("join-id").value.trim();
  const nick = $("join-nick").value.trim();
  if (!id || !nick) return showMsg("Nhập mã phòng và nickname");
  const pass = $("join-pass").value || null;
  try {
    const res = await joinRoom(id, nick, pass);
    enterRoom(id, res.ticket, nick, id);
  } catch (e) {
    showMsg(e.message);
  }
}

function handleNavigation(event) {
  const d = event.detail;
  if (!d || d.view !== "lobby") return;
  if (d.phase === "render") {
    const mount = $("mount-main");
    if (!mount) throw new Error("Missing #mount-main mount.");
    const user = getState().user;
    mount.innerHTML = renderLobby(user ? user.displayName : "bạn", lobbyActions);
  } else if (d.action === "open-modal") {
    openModal(d.modal);
  }
}

function handleClick(event) {
  const t = event.target;
  const card = t.closest("[data-modal]");
  const mount = $("mount-main");
  if (card && mount && mount.contains(card)) {
    return document.dispatchEvent(new CustomEvent("app:navigate", {
      detail: { view: "lobby", action: "open-modal", modal: card.dataset.modal },
    }));
  }
  const op = t.closest("[data-op]")?.dataset.op;
  if (op === "close") closeModal();
  else if (op === "create") onCreate();
  else if (op === "join-id") onJoinById();
  else if (op === "random-join") onRandomJoin();
}

export function initLobbyController() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  document.addEventListener("click", handleClick);
}
