const appState = {
  user: null,
  token: null,
  view: "auth",
  room: null,
  recentRooms: [],
};

export function getState() {
  return {
    ...appState,
    user: appState.user ? { ...appState.user } : null,
    token: appState.token,
    room: appState.room ? { ...appState.room } : null,
    recentRooms: [...appState.recentRooms],
  };
}

export function setUser(user) {
  appState.user = user ? { ...user } : null;
}

export function setToken(token) {
  appState.token = token || null;
}

export function setCurrentView(view) {
  appState.view = view;
}

export function setRoom(room) {
  appState.room = room && room.id
    ? { id: String(room.id), name: String(room.name ?? room.id) }
    : null;
}

export function setRecentRooms(rooms) {
  if (!Array.isArray(rooms)) {
    throw new TypeError("Recent rooms must be an array.");
  }
  appState.recentRooms = rooms.map((room) => ({ ...room }));
}