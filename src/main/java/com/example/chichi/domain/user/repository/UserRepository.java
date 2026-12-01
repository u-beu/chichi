package com.example.chichi.domain.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import com.example.chichi.domain.user.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByDiscordId(long discordId);

    boolean existsByDiscordId(long discordId);
}
