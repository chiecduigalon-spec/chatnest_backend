function escapeHTML(value) {
  return String(value || "").replace(/[&<>"']/g, (character) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  })[character]);
}

export function renderProfile(user) {
  const account = user || {};
  return `<section class="profile-view">
    <form class="card profile-card" data-profile-form>
      <h1>Hồ sơ cá nhân</h1>
      <label class="form-field"><span>Tên hiển thị</span>
        <input class="input" name="displayName" value="${escapeHTML(account.displayName)}" required maxlength="32">
      </label>
      <label class="form-field"><span>Giới thiệu</span>
        <textarea class="input" name="bio" maxlength="240">${escapeHTML(account.bio)}</textarea>
      </label>
      <p class="profile-status" role="status" aria-live="polite"></p>
      <button class="button" type="submit">Lưu thay đổi</button>
      <button class="button button--danger" type="button" data-logout>Đăng xuất</button>
    </form>
  </section>`;
}
