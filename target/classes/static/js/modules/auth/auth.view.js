export function renderAuthView(mode = "login") {
  const registering = mode === "register";
  return `
    <section class="auth-screen">
      <div class="auth-card card">
        <a class="auth-brand" href="#" aria-label="CHATCHAT">CHATCHAT</a>
        <div class="auth-tabs" role="tablist">
          <button class="auth-tab${registering ? "" : " is-active"}" type="button"
            data-auth-mode="login" role="tab" aria-selected="${!registering}">Đăng nhập</button>
          <button class="auth-tab${registering ? " is-active" : ""}" type="button"
            data-auth-mode="register" role="tab" aria-selected="${registering}">Đăng ký</button>
        </div>
        <form class="auth-form" data-auth-form>
          <label class="form-field">
            <span>Gmail</span>
            <input class="input" type="email" name="email" autocomplete="email" required>
          </label>
          ${registering ? `
          <label class="form-field">
            <span>Tên người dùng / Username</span>
            <input class="input" type="text" name="username" autocomplete="username"
              minlength="3" maxlength="20" pattern="[A-Za-z0-9_.\\-]{3,20}" required>
          </label>` : ""}
          <label class="form-field">
            <span>Mật khẩu</span>
            <div class="password-wrapper">
              <input class="input" name="password" type="password"
                ${registering ? 'minlength="8" maxlength="50"' : ""}
                autocomplete="${registering ? "new-password" : "current-password"}" required>
              <button class="password-toggle" type="button" data-password-toggle
                aria-label="Hiện mật khẩu" aria-pressed="false">
                <svg class="icon-eye" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                  stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z"></path>
                  <circle cx="12" cy="12" r="3"></circle>
                </svg>
                <svg class="icon-eye-closed" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                  stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z"></path>
                  <circle cx="12" cy="12" r="3"></circle>
                  <path d="m3 3 18 18"></path>
                </svg>
              </button>
            </div>
          </label>
          ${registering ? `
          <label class="form-field">
            <span>Nhập lại mật khẩu</span>
            <div class="password-wrapper">
              <input class="input" name="confirmPassword" type="password"
                autocomplete="new-password" required>
              <button class="password-toggle" type="button" data-password-toggle
                aria-label="Hiện mật khẩu" aria-pressed="false">
                <svg class="icon-eye" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                  stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z"></path>
                  <circle cx="12" cy="12" r="3"></circle>
                </svg>
                <svg class="icon-eye-closed" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                  stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                  <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z"></path>
                  <circle cx="12" cy="12" r="3"></circle>
                  <path d="m3 3 18 18"></path>
                </svg>
              </button>
            </div>
          </label>` : ""}
          <p class="auth-error" role="alert" aria-live="polite" hidden></p>
          <button class="button auth-submit" type="submit">${registering ? "Đăng ký" : "Đăng nhập"}</button>
        </form>
      </div>
    </section>`;
}
