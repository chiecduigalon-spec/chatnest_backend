const seedMessages = [
  { sender: "Minh Anh", text: "Chào mọi người, rất vui được gặp cả nhà!", time: "09:30" },
  { sender: "Hoàng Nam", text: "Chào bạn! Hôm nay mọi người thế nào?", time: "09:31" },
];

export function getRoomDetails(roomId, currentRoom) {
  const id = roomId || (currentRoom && currentRoom.id) || "VN8899";
  const saved = currentRoom && currentRoom.id === id ? currentRoom : null;
  return saved || { id, name: `Phòng ${id}`, hostName: "Thành viên", members: 2, capacity: 10 };
}

export function getInitialMessages() {
  return seedMessages.map((message) => ({ ...message, isOwn: false }));
}

export function getParticipants(user, room) {
  const members = [
    { name: user ? user.displayName : "Bạn", own: true },
    { name: "Minh Anh" }, { name: "Hoàng Nam" },
  ];
  const count = Math.max(1, Number(room && room.members) || members.length);
  while (members.length < count) members.push({ name: `Thành viên ${members.length + 1}` });
  return members.slice(0, count);
}
