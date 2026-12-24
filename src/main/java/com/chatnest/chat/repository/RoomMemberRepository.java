package com.chatnest.chat.repository;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import com.chatnest.chat.model.RoomMember;
import org.springframework.transaction.annotation.Transactional;

public interface RoomMemberRepository extends JpaRepository<RoomMember, RoomMember.Key> {
    boolean existsByRoomIdAndUserId(String roomId, String userId);
    @Transactional void deleteByRoomIdAndUserId(String roomId, String userId);
}