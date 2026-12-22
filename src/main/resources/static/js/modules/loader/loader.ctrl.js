function handleNavigation(event) {
  const mount = document.getElementById("app-loader");
  if (!mount) {
    throw new Error("Missing #app-loader mount.");
  }
  if (event.detail && event.detail.phase === "loading") {
    mount.innerHTML = '<div class="loader-spinner" role="status" aria-label="Đang tải"></div>';
  } else if (event.detail && event.detail.phase === "render") {
    mount.replaceChildren();
  }
}

export function initLoader() {
  document.addEventListener("app:navigate", handleNavigation);
}
