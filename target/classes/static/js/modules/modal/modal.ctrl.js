import {
  createRoom,
  joinRoom,
  listRooms,
  randomRoom,
} from "../../api/api-client.js";
import { getState, setRecentRooms, setRoom } from "../../core/state.js";
import { renderModal } from "./modal.view.js";

let initialized = false;
let availableRooms = [];

function mountElement() {
  const mount = document.getElementById("mount-modal");
  if (!mount) throw new Error("Missing #mount-modal mount.");
  return mount;
}

function showError(message) {
  const mount = mountElement();
  const error = mount.querySelector(".modal__error");
  if (error) {
    error.textContent = message;
    error.hidden = false;
  }
}

function renderRoomList(rooms) {
  const list = mountElement().querySelector(".room-list");
  if (!list) return;
  list.replaceChildren();
  if (rooms.length === 0) {
    const item = document.createElement("li");
    item.className = "room-list__item";
    item.textContent = "Chưa có phòng phù hợp.";
    list.append(item);
    return;
  }

  rooms.forEach((room) => {
    const item = document.createElement("li");
    item.className = "room-list__item";
    const details = document.createElement("span");
    details.append(document.createElement("strong"));
    details.firstElementChild.textContent = room.name;
    details.append(document.createElement("br"));
    const owner = document.createElement("small");
    owner.textContent = `Chủ phòng: ${room.ownerNickname}`;
    details.append(owner);
    const count = document.createElement("span");
    count.className = "room-list__count";
    count.textContent = `${room.currentSize}/${room.maxSize}`;
    const button = document.createElement("button");
    button.className = "button";
    button.type = "button";
    button.dataset.joinRoom = room.id;
    button.textContent = "Tham gia";
    item.append(details, count, button);
    list.append(item);
  });
}

async function loadRooms(type) {
  try {
    let rooms = await listRooms();
    if (type === "random-rooms") {
      rooms = rooms.filter((room) => room.currentSize < room.maxSize && !room.hasPassword);
    }
    availableRooms = rooms;
    renderRoomList(rooms);
  } catch (error) {
    showError(error.message);
  }
}

function showModal(type) {
  const user = getState().user;
  availableRooms = [];
  mountElement().innerHTML = renderModal(type, user ? user.displayName : "");
  if (type === "join-room" || type === "random-rooms") {
    loadRooms(type);
  }
}

function handleNavigation(event) {
  const detail = event.detail;
  if (!detail || detail.phase !== "render") return;
  if (detail.action === "open-modal") showModal(detail.modal);
  else mountElement().replaceChildren();
}

function enterRoom({roomId, ticket, nickname, roomName}) {
  const recentRooms = [
    { id: String(roomId), name: roomName || String(roomId) },
    ...getState().recentRooms.filter((room) => String(room.id) !== String(roomId)),
  ].slice(0, 6);
  setRecentRooms(recentRooms);
  localStorage.setItem("chatnest_recent_rooms", JSON.stringify(recentRooms));
  setRoom({ id: roomId, name: roomName });
  sessionStorage.setItem("chat_session", JSON.stringify({ roomId, ticket, nickname, roomName }));
  document.dispatchEvent(new CustomEvent("app:navigate", {
    detail: { view: "room", roomId: roomId },
  }));
}

async function handleClick(event) {
  const mount = mountElement();
  const close = event.target.closest("[data-modal-close]");
  if (close && mount.contains(close)) {
    mount.replaceChildren();
    return;
  }
  const join = event.target.closest("[data-join-room]");
  if (!join || !mount.contains(join)) return;
  const nickname = mount.querySelector('[name="nickname"]').value.trim();
  const password = mount.querySelector('[name="password"]')?.value || null;
  const room = availableRooms.find((item) => item.id === join.dataset.joinRoom);
  if (!room) return;
  if (!nickname) {
    showError("Hãy nhập nickname trước khi vào phòng.");
    return;
  }
  try {
    const response = await joinRoom(room.id, nickname, password);
    enterRoom({ roomId: room.id, ticket: response.ticket, nickname, roomName: room.name });
  } catch (error) {
    console.error("Failed to join room:", error);
    showError(error.message);
  }
}

async function handleSubmit(event) {
  const form = event.target.closest("[data-modal-form]");
  if (!form || !mountElement().contains(form)) return;
  event.preventDefault();
  const values = new FormData(form);
  const type = form.dataset.modalForm;
  const nickname = String(values.get("nickname") || "").trim();
  const password = String(values.get("password") || "") || null;
  if (!nickname) return;

  try {
    if (type === "create-room") {
      const name = String(values.get("roomName") || "").trim();
      const maxSize = Number(values.get("maxSize"));
      const created = await createRoom(name, nickname, maxSize, password);
      const response = await joinRoom(created.id, nickname, password);
      enterRoom({ roomId: created.id, ticket: response.ticket, nickname, roomName: created.name });
    } else if (type === "join-room") {
      const id = String(values.get("roomId") || "").trim();
      const response = await joinRoom(id, nickname, password);
      enterRoom({ roomId: id, ticket: response.ticket, nickname, roomName: response.room.name });
    } else if (type === "random-rooms") {
      try {
        const result = await randomRoom();
        const response = await joinRoom(result.roomId, nickname, null);
        enterRoom({ roomId: result.roomId, ticket: response.ticket, nickname, roomName: result.name });
      } catch (error) {
        if (error.status !== 404 && error.code !== "ROOM_NOT_FOUND") throw error;
        const created = await createRoom("Phòng ngẫu nhiên", nickname, 10, null);
        const response = await joinRoom(created.id, nickname, null);
        enterRoom({ roomId: created.id, ticket: response.ticket, nickname, roomName: created.name });
      }
    }
  } catch (error) {
    showError(error.message);
  }
}

export function initModalController() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  document.addEventListener("click", handleClick);
  document.addEventListener("submit", handleSubmit);
}
