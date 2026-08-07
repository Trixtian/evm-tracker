package com.trycore.evmtracker.repository;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trycore.evmtracker.entity.AuditLog;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    /** Newest first, capped by the caller so an unbounded table never floods the response. */
    List<AuditLog> findAllByOrderByOccurredAtDescIdDesc(Limit limit);
}
