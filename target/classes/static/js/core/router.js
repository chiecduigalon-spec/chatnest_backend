import { setCurrentView } from "./state.js";

const ROUTES = new Set(["auth", "lobby", "profile", "room"]);
const LOADER_DURATION_MS = 350;
let requestId = 0;
let initialized = false;

function emitNavigation(detail) {
  document.dispatchEvent(new CustomEvent("app:navigate", { detail }));
}

function handleNavigation(event) {
  const detail = event.detail;
  if (detail && detail.phase) return;
  if (!detail || !ROUTES.has(detail.view)) {
    console.error("Navigation request has an unknown view.", detail);
    return;
  }
  if (detail.action === "open-modal") {
    emitNavigation({ ...detail, phase: "render" });
    return;
  }
  setCurrentView(detail.view);
  const currentRequest = ++requestId;
  emitNavigation({ ...detail, phase: "loading" });
  window.setTimeout(() => {
    if (currentRequest === requestId) {
      emitNavigation({ ...detail, phase: "render" });
    }
  }, LOADER_DURATION_MS);
}

export function initRouter() {
  if (initialized) return;
  initialized = true;
  document.addEventListener("app:navigate", handleNavigation);
  emitNavigation({ view: "auth" });
}