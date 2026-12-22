import { setToken, setUser } from "../../core/state.js";
import { login, register } from "../../api/api-client.js";
import { renderAuthView } from "./auth.view.js";

let mode = "login";
let initialized = false;

function dispatchNavigation(view) {
  document.dispatchEvent(new CustomEvent("app:navigate", { detail: { view } }));
}

function renderAuth() {
  const mount = document.getElementById("mount-auth");
  const shell = document.getElementById("app-shell");
  if (!mount || !shell) throw new Error("Missing auth or shell mount.");
  shell.hidden = true;
  mount.hidden = false;
  mount.innerHTML = renderAuthView(mode);
}

function handleNavigation(event) {
  if (!event.detail || event.detail.phase !== "render") return;
  const mount = document.getElementById("mount-auth");
  if (!mount) throw new Error("Missing #mount-auth mount.");
  if (event.detail.view === "auth") {
    renderAuth();
  } else {
    mount.replaceChildren();
    mount.hidden = true;
  }
}

function handleClick(event) {
  const passwordToggle = event.target.closest("[data-password-toggle]");
  if (passwordToggle) {
    const wrapper = passwordToggle.closest(".password-wrapper");
    const input = wrapper?.querySelector('input[type="password"], input[type="text"]');
    if (!input) return;
    const visible = input.type === "password";
    input.type = visible ? "text" : "password";
    passwordToggle.setAttribute("aria-pressed", String(visible));
    passwordToggle.setAttribute("aria-label", visible ? "Ẩn mật khẩu" : "Hiện mật khẩu");
    return;
  }

  const tab = event.target.closest("[data-auth-mode]");
  if (!tab) return;
  mode = tab.dataset.authMode === "register" ? "register" : "login";
  renderAuth();
}

function clearAuthError(form) {
  const error = form.querySelector(".auth-error");
  if (!error) return;
  error.textContent = "";
  error.hidden = true;
}

function showAuthError(form, message) {
  const error = form.querySelector(".auth-error");
  if (!error) return;
  error.textContent = message;
  error.hidden = false;
}

function normalizeUsername(value) {
  const normalized = String(value || "")
    .replace(/[^A-Za-z0-9_.-]/g, "_")
    .slice(0, 20);
  return normalized.length >= 3 ? normalized : normalized.padEnd(3, "_");
}

function handleInput(event) {
  const form = event.target.closest("[data-auth-form]");
  if (form) clearAuthError(form);
}

async function handleSubmit(event) {
  const form = event.target.closest("[data-auth-form]");
  if (!form) return;
  event.preventDefault();
  clearAuthError(form);

  const submitButton = form.querySelector(".auth-submit");
  const data = new FormData(form);
  const registering = mode === "register";
  const email = String(data.get("email") || "").trim();
  const username = String(data.get("username") || "").trim() || email.split("@")[0];
  const password = String(data.get("password") || "");
  const confirmPassword = String(data.get("confirmPassword") || "");
  if (!email || !password) return;

  if (registering && password !== confirmPassword) {
    showAuthError(form, "Mật khẩu nhập lại không khớp.");
    return;
  }

  if (submitButton) submitButton.disabled = true;
  try {
    const apiUsername = normalizeUsername(username);
    const res = registering
      ? await register(email, apiUsername, password)
      : await login(email, password);

    setToken(res.token);
    setUser({
      id: res.user.id,
      username: res.user.username,
      email,
      displayName: res.user.username,
    });
    dispatchNavigation("lobby");
  } catch (error) {
    showAuthError(form, error.message || "Đăng nhập hoặc đăng ký không thành công.");
  } finally {
    if (submitButton) submitButton.disabled = false;
  }
}

export function initAuthController() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  document.addEventListener("click", handleClick);
  document.addEventListener("submit", handleSubmit);
  document.addEventListener("input", handleInput);
}
