package com.cricket.tournament.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByRole(UserRole role);

    long countByRoleAndStatus(UserRole role, UserStatus status);
}
