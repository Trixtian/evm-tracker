package com.trycore.evmtracker.service;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.AuditAction;
import com.trycore.evmtracker.dto.response.AuditLogResponseDTO;
import com.trycore.evmtracker.entity.AuditLog;
import com.trycore.evmtracker.repository.AuditLogRepository;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;

import lombok.RequiredArgsConstructor;

/**
 * Records traceability entries from the service layer rather than from a JPA lifecycle
 * callback: writing to the database during a flush is not safe, and an explicit call
 * makes the recorded detail meaningful instead of a generic dump of the entity.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditLogService {

    private static final int MINIMUM_PAGE_SIZE = 1;
    private static final int DEFAULT_PAGE_SIZE = 100;
    private static final int MAXIMUM_PAGE_SIZE = 500;

    private final AuditLogRepository auditLogRepository;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @Transactional
    public void record(AuditAction action, String entityType, Long entityId, String detail) {
        auditLogRepository.save(AuditLog.builder()
                .username(authenticatedUserProvider.currentUsernameOrSystem())
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .detail(detail)
                .build());
    }

    public List<AuditLogResponseDTO> findRecent(Integer requestedSize) {
        int requested = requestedSize == null ? DEFAULT_PAGE_SIZE : requestedSize;
        int size = Math.min(Math.max(requested, MINIMUM_PAGE_SIZE), MAXIMUM_PAGE_SIZE);
        return auditLogRepository.findAllByOrderByOccurredAtDescIdDesc(Limit.of(size)).stream()
                .map(this::toResponse)
                .toList();
    }

    private AuditLogResponseDTO toResponse(AuditLog auditLog) {
        return AuditLogResponseDTO.builder()
                .id(auditLog.getId())
                .username(auditLog.getUsername())
                .action(auditLog.getAction())
                .entityType(auditLog.getEntityType())
                .entityId(auditLog.getEntityId())
                .detail(auditLog.getDetail())
                .occurredAt(auditLog.getOccurredAt())
                .build();
    }
}
