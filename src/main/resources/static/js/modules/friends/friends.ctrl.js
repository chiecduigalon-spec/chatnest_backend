
import { getToken, API_BASE } from "../../api/api-client.js";

/*
 * Kết bạn:
 * - Tab Bạn bè: danh sách bạn, hủy kết bạn.
 * - Tab Lời mời: lời mời đến và lời mời đã gửi.
 * - Tab Thêm bạn: tìm username và gửi lời mời.
 * - Huy hiệu số lời mời đang chờ trên nút Bạn bè.
 */

const STYLE_ID = "friends-style";
const POLL_MS = 30000;
const SEARCH_DELAY_MS = 300;

let initialized = false;
let pollTimer = null;
let lastIncoming = 0;

const data = {
  friends: [],
  incoming: [],
  outgoing: [],
};

const ui = {
  backdrop: null,
  panel: null,
  tab: "friends",
  msg: "",
  msgOk: false,
  busy: false,
  query: "",
  results: [],
  searchSeq: 0,
  searchTimer: null,
  confirmUnfriend: null,
  confirmTimer: null,
  loading: false,
};

/* ====================== TOKEN VÀ GỌI API ====================== */

async function api(method, path, body) {
  const token = getToken();

  if (!token) {
    const error = new Error(
      "Hãy đăng nhập bằng tài khoản để dùng tính năng bạn bè."
    );

    error.code = "NO_TOKEN";
    throw error;
  }

  const headers = {
    Authorization: "Bearer " + token,
  };

  if (body !== undefined) {
    headers["Content-Type"] = "application/json";
  }

  const res = await fetch(`${API_BASE}/api/friends${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  // HTTP 204: thành công nhưng không có nội dung trả về.
  if (res.status === 204) {
    return null;
  }

  const json = await res.json().catch(() => ({}));

  if (!res.ok) {
    const error = new Error(
      json.message || "Có lỗi xảy ra, hãy thử lại."
    );

    error.code = json.code;
    error.status = res.status;

    throw error;
  }

  return json;
}

/* ====================== DỮ LIỆU ====================== */

async function refresh() {
  ui.loading = true;

  try {
    const overview = await api("GET", "");

    data.friends = overview.friends || [];
    data.incoming = overview.incoming || [];
    data.outgoing = overview.outgoing || [];

    lastIncoming = data.incoming.length;

    applyBadge();
  } catch (error) {
    if (
      error.code === "NO_TOKEN" ||
      error.status === 401 ||
      error.status === 403
    ) {
      data.friends = [];
      data.incoming = [];
      data.outgoing = [];

      lastIncoming = 0;

      applyBadge();
    }

    setMsg(error.message, false);
  } finally {
    ui.loading = false;
  }
}

async function pollBadge() {
  if (!getToken()) {
    lastIncoming = 0;
    applyBadge();
    return;
  }

  try {
    if (ui.panel) {
      await refresh();

      if (ui.panel) {
        render();
      }
    } else {
      const summary = await api("GET", "/summary");

      lastIncoming = Number(summary.incoming) || 0;

      applyBadge();
    }
  } catch (error) {
    // Nếu mất kết nối tạm thời, lần kiểm tra tiếp theo sẽ thử lại.
  }
}

/* ====================== THAO TÁC VÀ THÔNG BÁO ====================== */

async function act(action, okMessage) {
  if (ui.busy) return;

  ui.busy = true;

  render();

  try {
    const result = await action();

    const message =
      typeof okMessage === "function"
        ? okMessage(result)
        : okMessage;

    setMsg(message, true);

    await refresh();

    if (ui.tab === "add" && ui.query.length >= 2) {
      await runSearch(ui.query, true);
    }
  } catch (error) {
    setMsg(error.message, false);
  } finally {
    ui.busy = false;

    render();
  }
}

function setMsg(text, ok) {
  ui.msg = text || "";
  ui.msgOk = !!ok;
}

/* ====================== HUY HIỆU TRÊN NÚT BẠN BÈ ====================== */

function normalize(text) {
  return String(text || "")
    .normalize("NFC")
    .replace(/\s+/g, " ")
    .trim()
    .toLowerCase();
}

function isFriendsControl(element) {
  return (
    element.dataset.view === "friends" ||
    normalize(element.textContent).includes("bạn bè")
  );
}

function findFriendsButton() {
  const bar = document.getElementById("mount-topbar");

  if (!bar) return null;

  for (const element of bar.querySelectorAll(
    "button, a, [data-view]"
  )) {
    if (isFriendsControl(element)) {
      return element;
    }
  }

  return null;
}

function applyBadge() {
  const button = findFriendsButton();

  if (!button) return;

  const old = button.querySelector(".friends-badge");

  if (old) {
    old.remove();
  }

  if (lastIncoming > 0) {
    injectStyle();

    const badge = document.createElement("span");

    badge.className = "friends-badge";
    badge.textContent =
      lastIncoming > 9 ? "9+" : String(lastIncoming);

    badge.setAttribute(
      "aria-label",
      `${lastIncoming} lời mời kết bạn`
    );

    button.appendChild(badge);
  }
}

/* ====================== GIAO DIỆN ====================== */

function injectStyle() {
  if (document.getElementById(STYLE_ID)) return;

  const style = document.createElement("style");

  style.id = STYLE_ID;

  style.textContent = `
    .friends-badge {
      display: inline-block;
      min-width: 18px;
      height: 18px;
      margin-left: 6px;
      padding: 0 5px;
      border-radius: 9px;
      background: #ef4444;
      color: #fff;
      font-size: 11px;
      line-height: 18px;
      text-align: center;
    }

    .friends-backdrop {
      position: fixed;
      inset: 0;
      z-index: 9000;
      background: rgba(0, 0, 0, .45);
    }

    .friends-panel {
      position: fixed;
      top: 0;
      right: 0;
      bottom: 0;
      z-index: 9001;
      width: min(400px, 100vw);
      display: flex;
      flex-direction: column;
      color: var(--color-text-white, #fff);
      background: var(--color-bg-chat-sidebar, #1b1b30);
      border-left: 1px solid var(--color-border-dark, #33334d);
    }

    .friends-head {
      display: flex;
      align-items: center;
      justify-content: space-between;
      padding: 16px 20px;
      border-bottom: 1px solid var(--color-border-dark, #33334d);
    }

    .friends-head h2 {
      margin: 0;
      font-size: 18px;
    }

    .friends-close {
      border: 0;
      background: transparent;
      color: inherit;
      font-size: 22px;
      cursor: pointer;
    }

    .friends-tabs {
      display: flex;
      gap: 4px;
      padding: 8px 12px;
      border-bottom: 1px solid var(--color-border-dark, #33334d);
    }

    .friends-tab {
      flex: 1;
      padding: 8px 6px;
      border: 0;
      border-radius: 8px;
      cursor: pointer;
      font-size: 13px;
      color: var(--color-text-muted, #9a9ab5);
      background: transparent;
    }

    .friends-tab.active {
      color: #fff;
      background: var(--color-primary, #6366f1);
    }

    .friends-msg {
      min-height: 20px;
      margin: 0;
      padding: 8px 20px 0;
      font-size: 13px;
    }

    .friends-msg.error {
      color: #ff6b6b;
    }

    .friends-msg.ok {
      color: #4cd37b;
    }

    .friends-body {
      flex: 1;
      overflow-y: auto;
      padding: 8px 12px 20px;
    }

    .friends-section {
      margin: 14px 8px 4px;
      font-size: 12px;
      text-transform: uppercase;
      letter-spacing: .5px;
      color: var(--color-text-muted, #9a9ab5);
    }

    .friends-empty {
      margin: 16px 8px;
      color: var(--color-text-muted, #9a9ab5);
      font-size: 14px;
      line-height: 1.5;
    }

    .friends-row {
      display: flex;
      align-items: center;
      gap: 10px;
      padding: 8px;
      border-radius: 10px;
    }

    .friends-row:hover {
      background: rgba(255, 255, 255, .05);
    }

    .friends-avatar {
      flex: 0 0 36px;
      width: 36px;
      height: 36px;
      display: grid;
      place-items: center;
      border-radius: 50%;
      background: var(--color-bg-icon-box, #2c2c4a);
      font-weight: 600;
    }

    .friends-name {
      flex: 1;
      min-width: 0;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }

    .friends-actions {
      display: flex;
      gap: 6px;
      flex: 0 0 auto;
    }

    .friends-btn {
      padding: 6px 10px;
      border: 0;
      border-radius: 8px;
      cursor: pointer;
      font-size: 12px;
      color: #fff;
      background: var(--color-primary, #6366f1);
    }

    .friends-btn.secondary {
      background: rgba(255, 255, 255, .12);
    }

    .friends-btn.danger {
      background: #ef4444;
    }

    .friends-btn:disabled {
      opacity: .5;
      cursor: not-allowed;
    }

    .friends-tag {
      font-size: 12px;
      color: var(--color-text-muted, #9a9ab5);
    }

    .friends-search {
      width: 100%;
      padding: 10px 12px;
      margin: 8px 0;
      border-radius: 8px;
      color: inherit;
      font-size: 14px;
      background: rgba(255, 255, 255, .06);
      border: 1px solid var(--color-border-dark, #33334d);
    }
  `;

  document.head.appendChild(style);
}

function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);

  Object.assign(node, props);

  node.append(
    ...children.filter(
      (child) => child !== null && child !== undefined
    )
  );

  return node;
}

function btn(label, className, onClick, disabled = false) {
  const button = el(
    "button",
    {
      type: "button",
      className: "friends-btn " + className,
      disabled: disabled || ui.busy,
    },
    label
  );

  button.addEventListener("click", onClick);

  return button;
}

function personRow(name, actions) {
  return el(
    "div",
    { className: "friends-row" },

    el(
      "span",
      { className: "friends-avatar" },
      String(name || "?").trim().charAt(0).toUpperCase()
    ),

    el(
      "span",
      {
        className: "friends-name",
        title: name,
      },
      name
    ),

    el(
      "div",
      { className: "friends-actions" },
      ...actions
    )
  );
}

function emptyText(text) {
  return el(
    "p",
    { className: "friends-empty" },
    text
  );
}

/* ====================== TAB BẠN BÈ ====================== */

function renderFriendsTab(body) {
  if (!data.friends.length) {
    body.append(
      emptyText(
        'Bạn chưa có bạn bè nào. Sang tab "Thêm bạn" để tìm và gửi lời mời.'
      )
    );

    return;
  }

  for (const friend of data.friends) {
    const confirming =
      ui.confirmUnfriend === friend.userId;

    body.append(
      personRow(friend.username, [
        btn(
          confirming
            ? "Bấm lại để xác nhận"
            : "Hủy kết bạn",

          confirming ? "danger" : "secondary",

          () => {
            if (ui.confirmUnfriend === friend.userId) {
              clearTimeout(ui.confirmTimer);

              ui.confirmUnfriend = null;

              act(
                () =>
                  api(
                    "DELETE",
                    `/${encodeURIComponent(friend.userId)}`
                  ),

                `Đã hủy kết bạn với ${friend.username}.`
              );
            } else {
              ui.confirmUnfriend = friend.userId;

              clearTimeout(ui.confirmTimer);

              ui.confirmTimer = setTimeout(() => {
                ui.confirmUnfriend = null;
                render();
              }, 3000);

              render();
            }
          }
        ),
      ])
    );
  }
}

/* ====================== TAB LỜI MỜI ====================== */

function renderRequestsTab(body) {
  body.append(
    el(
      "h3",
      { className: "friends-section" },
      `Lời mời đến (${data.incoming.length})`
    )
  );

  if (!data.incoming.length) {
    body.append(
      emptyText("Không có lời mời nào đang chờ.")
    );
  }

  for (const request of data.incoming) {
    body.append(
      personRow(request.username, [
        btn(
          "Chấp nhận",
          "",
          () =>
            act(
              () =>
                api(
                  "POST",
                  `/requests/${request.id}/accept`
                ),

              `Bạn và ${request.username} đã là bạn bè.`
            )
        ),

        btn(
          "Từ chối",
          "secondary",
          () =>
            act(
              () =>
                api(
                  "POST",
                  `/requests/${request.id}/decline`
                ),

              "Đã từ chối lời mời."
            )
        ),
      ])
    );
  }

  body.append(
    el(
      "h3",
      { className: "friends-section" },
      `Lời mời đã gửi (${data.outgoing.length})`
    )
  );

  if (!data.outgoing.length) {
    body.append(
      emptyText("Bạn chưa gửi lời mời nào.")
    );
  }

  for (const request of data.outgoing) {
    body.append(
      personRow(request.username, [
        btn(
          "Hủy lời mời",
          "secondary",
          () =>
            act(
              () =>
                api(
                  "DELETE",
                  `/requests/${request.id}`
                ),

              "Đã hủy lời mời."
            )
        ),
      ])
    );
  }
}

/* ====================== KẾT QUẢ TÌM KIẾM ====================== */

function resultActions(result) {
  if (result.relation === "FRIEND") {
    return [
      el(
        "span",
        { className: "friends-tag" },
        "Đã là bạn bè"
      ),
    ];
  }

  if (result.relation === "REQUEST_SENT") {
    return [
      btn(
        "Hủy lời mời",
        "secondary",
        () =>
          act(
            () =>
              api(
                "DELETE",
                `/requests/${result.requestId}`
              ),

            "Đã hủy lời mời."
          )
      ),
    ];
  }

  if (result.relation === "REQUEST_RECEIVED") {
    return [
      btn(
        "Chấp nhận",
        "",
        () =>
          act(
            () =>
              api(
                "POST",
                `/requests/${result.requestId}/accept`
              ),

            `Bạn và ${result.username} đã là bạn bè.`
          )
      ),
    ];
  }

  return [
    btn(
      "Kết bạn",
      "",
      () =>
        act(
          async () => {
            return await api(
              "POST",
              "/requests",
              { username: result.username }
            );
          },

          (response) => {
            if (response?.status === "ACCEPTED") {
              return `Bạn và ${result.username} đã là bạn bè.`;
            }

            return `Đã gửi lời mời tới ${result.username}.`;
          }
        )
    ),
  ];
}

function fillResults(container) {
  container.replaceChildren();

  if (ui.query.length < 2) {
    container.append(
      emptyText(
        "Nhập ít nhất 2 ký tự của username để tìm."
      )
    );
  } else if (!ui.results.length) {
    container.append(
      emptyText("Không tìm thấy người dùng nào.")
    );
  }

  for (const result of ui.results) {
    container.append(
      personRow(
        result.username,
        resultActions(result)
      )
    );
  }
}

/* ====================== TAB THÊM BẠN ====================== */

function renderAddTab(body) {
  const input = el(
    "input",
    {
      type: "text",
      className: "friends-search",
      placeholder: "Tìm theo username...",
      value: ui.query,
      maxLength: 20,
      autocomplete: "off",
    }
  );

  input.setAttribute(
    "aria-label",
    "Tìm người dùng theo username"
  );

  const container = el(
    "div",
    { id: "friends-results" }
  );

  input.addEventListener("input", () => {
    ui.query = input.value.trim();

    clearTimeout(ui.searchTimer);

    ui.searchTimer = setTimeout(
      () => runSearch(ui.query, false),
      SEARCH_DELAY_MS
    );
  });

  body.append(input, container);

  fillResults(container);

  setTimeout(() => input.focus(), 0);
}

async function runSearch(query, silent) {
  const seq = ++ui.searchSeq;

  if (query.length < 2) {
    ui.results = [];
  } else {
    try {
      const found = await api(
        "GET",
        `/search?q=${encodeURIComponent(query)}`
      );

      // Bỏ kết quả cũ nếu người dùng đã nhập truy vấn mới.
      if (seq !== ui.searchSeq) return;

      ui.results = found;

      if (!silent) {
        setMsg("", false);
      }
    } catch (error) {
      if (seq !== ui.searchSeq) return;

      ui.results = [];

      setMsg(error.message, false);
    }
  }

  const container = document.getElementById(
    "friends-results"
  );

  if (container) {
    fillResults(container);
  }

  const messageElement =
    ui.panel &&
    ui.panel.querySelector(".friends-msg");

  if (messageElement) {
    messageElement.textContent = ui.msg;

    messageElement.className =
      "friends-msg " +
      (ui.msg
        ? ui.msgOk
          ? "ok"
          : "error"
        : "");
  }
}

/* ====================== RENDER BẢNG BẠN BÈ ====================== */

function render() {
  if (!ui.panel) return;

  const focusedSearch =
    document.activeElement &&
    document.activeElement.classList &&
    document.activeElement.classList.contains(
      "friends-search"
    );

  const tab = (id, label) => {
    const button = el(
      "button",
      {
        type: "button",
        className:
          "friends-tab" +
          (ui.tab === id ? " active" : ""),
      },
      label
    );

    button.addEventListener("click", () => {
      ui.tab = id;

      setMsg("", false);

      render();
    });

    return button;
  };

  const close = el(
    "button",
    {
      type: "button",
      className: "friends-close",
      title: "Đóng",
    },
    "×"
  );

  close.setAttribute("aria-label", "Đóng");

  close.addEventListener("click", closePanel);

  const message = el(
    "p",
    {
      className:
        "friends-msg " +
        (ui.msg
          ? ui.msgOk
            ? "ok"
            : "error"
          : ""),
    },
    ui.msg
  );

  message.setAttribute("role", "status");

  const body = el(
    "div",
    { className: "friends-body" }
  );

  if (ui.tab === "friends") {
    renderFriendsTab(body);
  } else if (ui.tab === "requests") {
    renderRequestsTab(body);
  } else {
    renderAddTab(body);
  }

  ui.panel.replaceChildren(
    el(
      "div",
      { className: "friends-head" },
      el("h2", {}, "Bạn bè"),
      close
    ),

    el(
      "div",
      { className: "friends-tabs" },
      tab(
        "friends",
        `Bạn bè (${data.friends.length})`
      ),
      tab(
        "requests",
        `Lời mời (${data.incoming.length})`
      ),
      tab("add", "Thêm bạn")
    ),

    message,
    body
  );

  if (focusedSearch) {
    const input =
      ui.panel.querySelector(".friends-search");

    if (input) {
      input.focus();
    }
  }
}

/* ====================== MỞ / ĐÓNG BẢNG ====================== */

export async function openFriendsPanel() {
  if (ui.panel) return;

  injectStyle();

  ui.backdrop = el(
    "div",
    { className: "friends-backdrop" }
  );

  ui.backdrop.addEventListener(
    "click",
    closePanel
  );

  ui.panel = el(
    "aside",
    { className: "friends-panel" }
  );

  ui.panel.setAttribute("role", "dialog");

  ui.panel.setAttribute(
    "aria-label",
    "Bạn bè"
  );

  document.body.append(
    ui.backdrop,
    ui.panel
  );

  ui.tab = "friends";
  ui.query = "";
  ui.results = [];

  setMsg("", false);

  render();

  await refresh();

  if (
    ui.panel &&
    lastIncoming > 0 &&
    ui.tab === "friends"
  ) {
    ui.tab = "requests";
  }

  render();
}

export function closePanel() {
  clearTimeout(ui.searchTimer);
  clearTimeout(ui.confirmTimer);

  ui.confirmUnfriend = null;

  if (ui.backdrop) {
    ui.backdrop.remove();
  }

  if (ui.panel) {
    ui.panel.remove();
  }

  ui.backdrop = null;
  ui.panel = null;
}

/* ====================== BẮT SỰ KIỆN NÚT BẠN BÈ ====================== */

function onClick(event) {
  const element =
    event.target.closest &&
    event.target.closest(
      "#mount-topbar a, #mount-topbar button, #mount-topbar [data-view]"
    );

  if (!element || !isFriendsControl(element)) {
    return;
  }

  event.preventDefault();
  event.stopPropagation();

  openFriendsPanel();
}

/* ====================== KHỞI TẠO CONTROLLER ====================== */

export function initFriendsController() {
  if (initialized) return;

  initialized = true;

  document.addEventListener(
    "click",
    onClick,
    true
  );

  document.addEventListener(
    "keydown",
    (event) => {
      if (event.key === "Escape") {
        closePanel();
      }
    }
  );

  document.addEventListener(
    "app:navigate",
    () => {
      setTimeout(applyBadge, 80);
    }
  );

  setTimeout(pollBadge, 1500);

  pollTimer = setInterval(
    pollBadge,
    POLL_MS
  );
}
