// package com.chatnest.chat.repository;

// import com.chatnest.chat.model.Room;
// import org.springframework.jdbc.core.JdbcTemplate;
// import org.springframework.stereotype.Component;

// import java.sql.ResultSet;
// import java.sql.SQLException;
// import java.time.Instant;
// import java.time.OffsetDateTime;
// import java.time.ZoneOffset;
// import java.util.List;

// /** Lưu thông tin phòng (không gồm danh sách thành viên đang online) vào bảng rooms. */
// @Component
// public class RoomStore {

//     private static final int DEFAULT_MAX_SIZE = 20;

//     private final JdbcTemplate jdbc;

//     public RoomStore(JdbcTemplate jdbc) {
//         this.jdbc = jdbc;
//     }

//     public void save(Room r) {
//         jdbc.update("""
//                 INSERT INTO rooms (id, name, password, max_limit, status, ownerNickname,
//                                    creator_ip, created_at, last_active_at)
//                 VALUES (?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?)
//                 """,
//                 r.getId(), r.getName(), r.getPasswordHash(), r.getMaxSize(), r.getOwnerNickname(),
//                 r.getCreatorIp(), utc(r.getCreatedAt()), utc(r.getLastActiveAt()));
//     }

//     public void touch(String roomId, Instant at) {
//         jdbc.update("UPDATE rooms SET last_active_at = ? WHERE id = ?", utc(at), roomId);
//     }

//     public void delete(String roomId) {
//         jdbc.update("DELETE FROM rooms WHERE id = ?", roomId);   // tin nhắn và file của phòng bị xóa theo (CASCADE)
//     }

//     public List<Room> loadAll() {
//         return jdbc.query("""
//                 SELECT id, name, password, max_limit, ownerNickname, creator_ip, created_at, last_active_at
//                 FROM rooms
//                 """, RoomStore::map);
//     }

//     private static Room map(ResultSet rs, int rowNum) throws SQLException {
//         int max = rs.getInt("max_limit");
//         if (rs.wasNull()) max = DEFAULT_MAX_SIZE;

//         String owner = rs.getString("ownerNickname");
//         String ip = rs.getString("creator_ip");
//         Instant created = instant(rs, "created_at");
//         Instant lastActive = instant(rs, "last_active_at");
//         if (created == null) created = Instant.now();

//         return new Room(rs.getString("id"), rs.getString("name"), max, rs.getString("password"),
//                 owner == null ? "?" : owner, ip == null ? "unknown" : ip, created, lastActive);
//     }

//     private static Instant instant(ResultSet rs, String column) throws SQLException {
//         OffsetDateTime t = rs.getObject(column, OffsetDateTime.class);
//         return t == null ? null : t.toInstant();
//     }

//     private static OffsetDateTime utc(Instant i) {
//         return OffsetDateTime.ofInstant(i, ZoneOffset.UTC);
//     }
// }
