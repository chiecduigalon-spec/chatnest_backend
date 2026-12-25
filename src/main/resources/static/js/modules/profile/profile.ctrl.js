import { logout } from "../../api/api-client.js";
import { getState, setToken, setUser } from "../../core/state.js";
import { renderProfile } from "./profile.view.js";

let initialized = false;

function handleNavigation(event) {
  if (!event.detail || event.detail.phase !== "render" || event.detail.view !== "profile") return;
  const mount = document.getElementById("mount-main");
  if (!mount) throw new Error("Missing #mount-main mount.");
  mount.innerHTML = renderProfile(getState().user);
}

function handleSubmit(event) {
  const form = event.target.closest("[data-profile-form]");
  const mount = document.getElementById("mount-main");
  if (!form || !mount || !mount.contains(form)) return;
  event.preventDefault();
  const values = new FormData(form);
  const displayName = String(values.get("displayName") || "").trim();
  const status = form.querySelector(".profile-status");
  if (!displayName) {
    status.textContent = "Tên hiển thị không được để trống.";
    return;
  }
  setUser({ ...getState().user, displayName, bio: String(values.get("bio") || "").trim() });
  status.textContent = "Đã lưu thay đổi.";
}

async function handleClick(event) {
  const button = event.target.closest("[data-logout]");
  const mount = document.getElementById("mount-main");
  if (!button || !mount || !mount.contains(button)) return;
  try {
    await logout();
  } catch {
    alert("Không đăng xuất được, hãy kiểm tra mạng rồi thử lại.");
    return;
  }
  localStorage.clear();
  sessionStorage.clear();
  setToken(null);
  setUser(null);
  document.dispatchEvent(new CustomEvent("app:navigate", { detail: { view: "auth" } }));
}

export function initProfileController() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  document.addEventListener("click", handleClick);
  document.addEventListener("submit", handleSubmit);
}
