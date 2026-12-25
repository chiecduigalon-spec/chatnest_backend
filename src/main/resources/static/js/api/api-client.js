
const TOKEN_KEY = 'chatnest_token';
const USER_KEY = 'chatnest_user';

// Xác định địa chỉ Backend
const isSameOrigin =
  location.port === "" ||
  location.port === "80" ||
  location.port === "8080";

// Khi chạy Live Server (5500), gọi trực tiếp Spring Boot (8080)
export const API_BASE = isSameOrigin
  ? ""
  : "http://localhost:8080";

// Địa chỉ WebSocket
export const WS_BASE = isSameOrigin
  ? `${location.protocol === "https:" ? "wss" : "ws"}://${location.host}`
  : "ws://localhost:8080";


export const getToken = () => localStorage.getItem(TOKEN_KEY);
export const getUser = () => JSON.parse(localStorage.getItem(USER_KEY) || 'null');

export function logout() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

async function request(url, { method = 'GET', body } = {}) {
  const headers = { 'Content-Type': 'application/json' };
  const token = getToken();
  if (token) headers['Authorization'] = 'Bearer ' + token;

  const API = API_BASE + url;
  const res = await fetch(API, {
    method,
    credentials:'include',
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });

  let data = null;
  try { data = await res.json(); } catch { /* body rỗng */ }

  if (!res.ok) {
    if (res.status === 401 && token) logout();      // token hết hạn
    const err = new Error(data?.message || 'Có lỗi xảy ra');
    err.code = data?.code;
    err.status = res.status;
    throw err;
  }
  return data;
}

async function auth(path, payload) {
  const data = await request(path, { method: 'POST', body: payload });
  localStorage.removeItem(TOKEN_KEY);
  sessionStorage.setItem(USER_KEY, JSON.stringify(data.user));
  return data;
}

export const me = () => request('/api/auth/me');

export const register = (email, username, password) => auth('/api/auth/register', { email, username, password });
export const login = (identifier, password) => auth('/api/auth/login', { identifier, password });
export const listRooms = () => request('/api/rooms');
export const getRoom = (roomId) =>
  request(`/api/rooms/${encodeURIComponent(roomId)}`);
export const createRoom = (name, nickname, maxSize, password) =>
  request('/api/rooms', {
    method: 'POST',
    credentials: 'include',
    headers: {'Content-Type': 'application.json'},
    body: { name, nickname, maxSize: maxSize ? Number(maxSize) : null, password: password || null },
  });
export const joinRoom = (roomId, nickname, password) =>
  request(`/api/rooms/${encodeURIComponent(roomId)}/join`,
          { method: 'POST', body: { nickname, password: password || null } });
export const randomRoom = () => request('/api/rooms/random', { method: 'POST' });
export const listRoomMembers = (roomId) =>
  request(`/api/rooms/${encodeURIComponent(roomId)}/members`);
export const leaveRoom = (roomId, nickname) =>
  request(`/api/rooms/${encodeURIComponent(roomId)}/members/${encodeURIComponent(nickname)}`,
          { method: 'DELETE' });
export const getRoomMessages = (roomId, limit = 50) =>
  request(`/api/rooms/${encodeURIComponent(roomId)}/messages?limit=${limit}`);
export const getStickers = () => request('/api/stickers');