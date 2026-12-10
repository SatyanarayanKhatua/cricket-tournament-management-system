package com.cricket.tournament.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cricket.tournament.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
