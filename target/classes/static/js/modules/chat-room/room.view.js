function escapeHTML(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

export function renderRoomView(roomName, roomId) {
  return `<section class="chat-room">
    <div class="chat-room__conversation">
      <header class="chat-room__header">
        <h1 class="chat-room__name">${escapeHTML(roomName)}</h1>
        <span id="chat-status" class="chat-room__status-badge">Đang kết nối...</span>
        <button class="chat-room__id" type="button" data-room-op="copy"
          aria-label="Sao chép mã phòng">#${escapeHTML(roomId)}</button>
        <button class="button button--danger chat-room__leave" type="button"
          data-room-op="leave">Rời phòng</button>
      </header>
      <div id="chat-messages" class="chat-room__feed" aria-live="polite"></div>
      <p id="chat-typing" class="chat-room__status" role="status" aria-live="polite"></p>
      <div id="sticker-panel" class="sticker-panel" hidden></div>
      <form class="chat-room__composer" data-room-form>
        <button class="button chat-room__sticker-btn" type="button"
          data-room-op="sticker" aria-label="Chọn sticker">☺</button>
        <button class="button chat-room__attach-btn" type="button"
          data-room-op="attach" aria-label="Đính kèm ảnh hoặc file">📎</button>
        <input id="chat-file" type="file" hidden
          accept=".png,.jpg,.jpeg,.gif,.webp,.pdf,.txt,.docx,.xlsx,.pptx,.zip">
        <input class="input" id="chat-input" name="message" aria-label="Tin nhắn"
          placeholder="Nhập tin nhắn..." maxlength="500" autocomplete="off" required>
        <button class="button" type="submit">Gửi</button>
      </form>
    </div>
    <aside class="participants-panel">
      <h2 class="participants-panel__title">Thành viên</h2>
      <ul id="chat-users"></ul>
    </aside>
  </section>`;
}
