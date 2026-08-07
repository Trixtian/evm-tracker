package com.trycore.evmtracker.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.trycore.evmtracker.common.SecurityConstants;
import com.trycore.evmtracker.domain.AuditAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Immutable trace of who did what. Written explicitly from the service layer rather than
 * from a JPA lifecycle callback, because persisting during a flush is not safe.
 */
@Entity
@Table(name = "audit_logs", indexes = @Index(name = "idx_audit_logs_occurred_at", columnList = "occurred_at"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class AuditLog {

    private static final int ENTITY_TYPE_MAX_LENGTH = 60;
    private static final int DETAIL_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @Column(name = "username", nullable = false, length = SecurityConstants.USERNAME_MAX_LENGTH)
    @ToString.Include
    private String username;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20)
    @ToString.Include
    private AuditAction action;

    @Column(name = "entity_type", nullable = false, length = ENTITY_TYPE_MAX_LENGTH)
    private String entityType;

    /** Null for actions that are not bound to a record, such as LOGIN. */
    @Column(name = "entity_id")
    private Long entityId;

    @Column(name = "detail", length = DETAIL_MAX_LENGTH)
    private String detail;

    @CreationTimestamp
    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;
}
