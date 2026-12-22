function escapeHTML(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

export function renderLobby(userName, actions) {
  const cards = actions.map((action) => `
    <article class="card action-card">
      <span class="action-card__icon" aria-hidden="true">${escapeHTML(action.icon)}</span>
      <h2 class="action-card__title">${escapeHTML(action.title)}</h2>
      <p class="action-card__description">${escapeHTML(action.description)}</p>
      <button class="button" type="button" data-modal="${escapeHTML(action.modal)}">
        ${escapeHTML(action.button)}
      </button>
    </article>`).join("");
  return `<section class="lobby">
    <header class="lobby__header">
      <h1 class="lobby__title">Xin chào, ${escapeHTML(userName)}!</h1>
      <p class="lobby__subtitle">Hãy chọn một hoạt động để bắt đầu trò chuyện.</p>
    </header>
    <div class="lobby__cards">${cards}</div>
  </section>`;
}

  export function renderModal(name) {
  const body = {
    "create-room": `
      <h3>Tạo phòng mới</h3>
      <input id="new-name" placeholder="Tên phòng" maxlength="50">
      <input id="new-nick" placeholder="Nickname của bạn" maxlength="20">
      <input id="new-max" type="number" min="2" max="100" value="10">
      <input id="new-pass" type="password" placeholder="Mật khẩu (tùy chọn)">
      <button class="button" type="button" data-op="create">Tạo phòng</button>`,
    "join-room": `
      <h3>Tham gia phòng</h3>
      <input id="join-nick" placeholder="Nickname của bạn" maxlength="20">
      <input id="join-id" placeholder="Mã phòng">
      <input id="join-pass" type="password" placeholder="Mật khẩu (nếu có)">
      <button class="button" type="button" data-op="join-id">Tham gia</button>
      <h4>Hoặc chọn phòng đang mở</h4>
      <div id="room-list"></div>`,
    "random-rooms": `
      <h3>Phòng ngẫu nhiên</h3>
      <input id="join-nick" placeholder="Nickname của bạn" maxlength="20">
      <div id="room-list"></div>`,
    "auth": `
      <h3>Đăng nhập / Đăng ký</h3>
      <input id="auth-user" placeholder="Tên đăng nhập" maxlength="20">
      <input id="auth-pass" type="password" placeholder="Mật khẩu (tối thiểu 8 ký tự)" maxlength="64">
      <div class="row">
        <button class="button" type="button" data-auth="login">Đăng nhập</button>
        <button class="button" type="button" data-auth="register">Đăng ký</button>
      </div>
      <p id="auth-msg" class="msg"></p>`,
  }[name] || "";
  return `<div class="modal-backdrop"><div class="modal card">
      ${body}
      <p id="modal-msg" class="msg"></p>
      <button class="button" type="button" data-op="close">Đóng</button>
    </div></div>`;

}
