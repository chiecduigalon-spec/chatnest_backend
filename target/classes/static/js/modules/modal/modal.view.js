function escapeHTML(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

function field(label, name, value = "", attributes = "") {
  return `<label class="form-field"><span>${label}</span>
    <input class="input" name="${name}" value="${escapeHTML(value)}" ${attributes}></label>`;
}

function roomRows(rooms) {
  return rooms.map((room) => `<li class="room-list__item">
    <span><strong>${escapeHTML(room.name)}</strong><br>
      <small>Chủ phòng: ${escapeHTML(room.ownerNickname)}</small></span>
    <span class="room-list__count">${room.currentSize}/${room.maxSize}</span>
    <button class="button" type="button" data-join-room="${escapeHTML(room.id)}">Tham gia</button>
  </li>`).join("");
}

export function renderModal(type, userName, rooms = []) {
  const title = type === "create-room" ? "Tạo phòng mới"
    : type === "join-room" ? "Tham gia phòng" : "Phòng ngẫu nhiên";
  let content = "";
  if (type === "create-room") {
    content = `<form class="modal__form" data-modal-form="create-room">
      ${field("Tên phòng", "roomName", "", "required maxlength=40")}
      ${field("Nickname", "nickname", userName, "required minlength=2 maxlength=20")}
      ${field("Số người tối đa", "maxSize", "10", "required type=number min=2 max=10")}
      ${field("Mật khẩu phòng (không bắt buộc)", "password", "", "type=password")}
      ${actions("Tạo &amp; Vào phòng")}</form>`;
  } else if (type === "join-room") {
    content = `<form class="modal__form" data-modal-form="join-room">
      ${field("Nickname", "nickname", userName, "required minlength=2 maxlength=20")}
      ${field("Mã phòng", "roomId", "", "required")}
      ${field("Mật khẩu phòng (không bắt buộc)", "password", "", "type=password")}
      <ul class="room-list"></ul>
      ${actions("Vào phòng")}</form>`;
  } else {
    content = `<form class="modal__form" data-modal-form="random-rooms">
      ${field("Nickname", "nickname", userName, "required minlength=2 maxlength=20")}
      <ul class="room-list">${roomRows(rooms)}</ul>
      <footer class="modal__footer">
        <button class="button" type="submit">Ghép phòng ngẫu nhiên</button>
      </footer></form>`;
  }
  return `<div class="modal-backdrop" data-modal-backdrop>
    <section class="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title">
      <button class="button button--secondary modal__close" type="button"
        data-modal-close aria-label="Đóng">×</button>
      <h2 class="modal__title" id="modal-title">${title}</h2>${content}
      <p class="modal__error" role="alert" hidden></p>
    </section>
  </div>`;
}

function actions(submitLabel) {
  return `<footer class="modal__footer">
    <button class="button button--secondary" type="button" data-modal-close>Hủy</button>
    <button class="button" type="submit">${submitLabel}</button>
  </footer>`;
}
