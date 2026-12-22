package com.chatnest.chat.repository;

import com.chatnest.chat.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, String> {
    Optional<User> findByUsernameLower(String usernameLower);
    boolean existsByUsernameLower(String usernameLower);
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
}