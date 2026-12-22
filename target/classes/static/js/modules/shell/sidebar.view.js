function escapeHTML(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

export function renderSidebar(recentRooms = []) {
  const rooms = recentRooms.map((room) => `
    <button class="sidebar__room" type="button" data-room-id="${escapeHTML(room.id)}">
      <span aria-hidden="true">#</span><span>${escapeHTML(room.name || room.id)}</span>
    </button>`).join("");
  const recentContent = recentRooms.length
    ? rooms
    : '<p class="sidebar__version">Chưa có phòng nào</p>';
  return `<button class="button sidebar__create" type="button" data-modal="create-room">
      + Tạo phòng mới
    </button>
    <section class="sidebar__section" aria-label="Phòng gần đây">
      <h2 class="sidebar__label">PHÒNG GẦN ĐÂY</h2>
      <div class="sidebar__recent">${recentContent}</div>
    </section>
    <p class="sidebar__version">Phiên bản 1.0</p>`;
}
