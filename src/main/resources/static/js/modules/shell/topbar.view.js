import { topbarItems } from "./topbar.data.js";

export function renderTopbar(activeView = "lobby") {
  const activeSection = activeView === "room" ? "lobby" : activeView;
  const links = topbarItems.map(({ label, view, icon }) => {
    const active = view === activeSection;
    const enabled = view === "lobby" || view === "profile" || view === "friends";
    return `<button class="topbar__item${active ? " topbar__item--active" : ""}"
      type="button"${enabled ? ` data-view="${view}"` : " disabled"}
      aria-label="${label}"${active ? ' aria-current="page"' : ""}>
      ${icon}<span>${label}</span></button>`;
  }).join("");
  return `<a class="topbar__logo" href="#" data-view="lobby">CHATCHAT</a>
    <nav class="topbar__nav" aria-label="Điều hướng chính">${links}</nav>`;
}
