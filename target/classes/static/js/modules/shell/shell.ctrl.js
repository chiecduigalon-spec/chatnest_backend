import { joinRoom } from "../../api/api-client.js";
import { getState, setRecentRooms, setRoom } from "../../core/state.js";
import { renderSidebar } from "./sidebar.view.js";
import { renderTopbar } from "./topbar.view.js";

let initialized = false;
const shellViews = new Set(["lobby", "profile", "room"]);

// Phòng lưu trong bộ nhớ của backend nên khởi động lại backend là phòng cũ mất.
// Khi vào phòng "gần đây" bị 404 thì xóa phòng đó khỏi danh sách và vẽ lại thanh bên.
function removeRecentRoom(roomId) {
  const remaining = getState().recentRooms.filter((item) => String(item.id) !== String(roomId));
  setRecentRooms(remaining);
  try {
    localStorage.setItem("chatnest_recent_rooms", JSON.stringify(remaining));
  } catch (error) {
    console.error("Failed to update recent rooms in localStorage:", error);
  }
  const sidebar = document.getElementById("mount-sidebar");
  if (sidebar) sidebar.innerHTML = renderSidebar(getState().recentRooms);
}

function handleNavigation(event) {
  const detail = event.detail;
  if (!detail || detail.phase !== "render" || !shellViews.has(detail.view)) return;
  const shell = document.getElementById("app-shell");
  const topbar = document.getElementById("mount-topbar");
  const sidebar = document.getElementById("mount-sidebar");
  if (!shell || !topbar || !sidebar) throw new Error("Missing app shell mount.");
  const state = getState();
  if (state.recentRooms.length === 0) {
    const storedRooms = localStorage.getItem("chatnest_recent_rooms");
    if (storedRooms) {
      try {
        const parsedRooms = JSON.parse(storedRooms);
        if (Array.isArray(parsedRooms)) setRecentRooms(parsedRooms);
        else console.error("Invalid recent rooms data in localStorage.");
      } catch (error) {
        console.error("Failed to read recent rooms from localStorage:", error);
      }
    }
  }
  shell.hidden = false;
  topbar.innerHTML = renderTopbar(detail.view);
  sidebar.innerHTML = renderSidebar(getState().recentRooms);
}

async function handleClick(event) {
  const control = event.target.closest("[data-view], [data-modal], [data-room-id]");
  if (!control) return;
  if (!control.closest("#mount-topbar, #mount-sidebar")) return;
  if (control.matches("a")) event.preventDefault();
  let detail;
  if (control.dataset.modal) {
    detail = { view: getState().view, action: "open-modal", modal: control.dataset.modal };
  } else if (control.dataset.roomId) {
    const roomId = control.dataset.roomId;
    const nickname = getState().user?.displayName;
    if (!nickname) {
      detail = { view: getState().view, action: "open-modal", modal: "join-room" };
    } else {
      try {
        const room = getState().recentRooms.find((item) => String(item.id) === roomId);
        const response = await joinRoom(roomId, nickname, null);
        const roomName = response.room?.name || room?.name || roomId;
        setRoom({ id: roomId, name: roomName });
        sessionStorage.setItem("chat_session", JSON.stringify({
          roomId,
          ticket: response.ticket,
          nickname,
          roomName,
          at: Date.now(),   // màn hình phòng chat kiểm tra vé còn sống 30 giây dựa vào mốc này
        }));
        detail = { view: "room", roomId };
      } catch (error) {
        if (error.code === "INVALID_PASSWORD") {
          detail = { view: getState().view, action: "open-modal", modal: "join-room" };
        } else if (error.code === "ROOM_NOT_FOUND") {
          removeRecentRoom(roomId);   // phòng không còn tồn tại
          return;
        } else {
          console.error("Failed to join recent room:", error);
          return;
        }
      }
    }
  } else {
    detail = { view: control.dataset.view };
  }
  document.dispatchEvent(new CustomEvent("app:navigate", { detail }));
}

export function initShellController() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  document.addEventListener("click", handleClick);
}
