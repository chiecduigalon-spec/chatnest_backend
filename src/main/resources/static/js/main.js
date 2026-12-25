
import { getToken, me } from "./api/api-client.js";
import { setToken, setUser } from "./core/state.js";

import { initRouter } from "./core/router.js";
import { initAuthController } from "./modules/auth/auth.ctrl.js";
import { initVerifyController } from "./modules/verify/verify.ctrl.js";
import { initLoader } from "./modules/loader/loader.ctrl.js";
import { initLobbyController } from "./modules/lobby/lobby.ctrl.js";
import { initModalController } from "./modules/modal/modal.ctrl.js";
import { initProfileController } from "./modules/profile/profile.ctrl.js";
import { initRoomController } from "./modules/chat-room/room.ctrl.js";
import { initShellController } from "./modules/shell/shell.ctrl.js";
import { initFriendsController } from "./modules/friends/friends.ctrl.js";

// Khởi tạo các bộ điều khiển giao diện
initLoader();
initAuthController();
// Tạm tắt màn hình nhập mã vì backend chưa gửi mã (bật lại cùng app.verify.enabled)
// initVerifyController();
initShellController();
initLobbyController();
initModalController();
initRoomController();
initProfileController();

// Khởi tạo chức năng kết bạn
initFriendsController();

// Khởi tạo bộ định tuyến
initRouter();

async function restoreSession() {
  const token = getToken();

  if (!token) return;

  try {
    const user = await me();

    setToken(token);

    setUser({
      id: user.id,
      username: user.username,
      displayName: user.username,
    });

    document.dispatchEvent(
      new CustomEvent("app:navigate", {
        detail: { view: "lobby" },
      })
    );
  } catch (error) {
    console.error("Không thể xác thực phiên đăng nhập.", error);
  }
}

restoreSession();
