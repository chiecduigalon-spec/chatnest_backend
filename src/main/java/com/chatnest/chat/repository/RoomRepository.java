package com.chatnest.chat.repository;

import java.util.List;
import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import com.chatnest.chat.model.Room;


public interface RoomRepository extends JpaRepository<Room, String> {
    long countByCreatorId(String creatorId);
    List<Room> findByOrderByCreatedAtDesc();
    List<Room> findByLastActiveAtBefore(Instant limit);
}
