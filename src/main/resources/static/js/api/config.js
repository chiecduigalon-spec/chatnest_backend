/**Dùng fetch(API_BASE + "api/rooms") và new WebSocket(WS_BASE + "ws/rooms"+id+"?ticket=" + token) */

const isDevServer = location.port === "5500";
export const API_BASE = isDevServer ? "http://localhost" : "";
export const WS_BASE = (isDevServer ? "ws://localhost:8080" :
  (location.protocol === "https:" ? "wss://" : "ws://") + location.host);

// Địa chỉ HTTP của backend, dùng cho API sticker, lịch sử tin nhắn và ảnh sticker.
// Live Server (cổng 5500) gọi thẳng backend 8080; còn lại dùng cùng địa chỉ với trang web.
export const BACKEND_BASE = isDevServer ? "http://localhost:8080" : "";
