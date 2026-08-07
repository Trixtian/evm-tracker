package com.trycore.evmtracker.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import com.trycore.evmtracker.common.DomainConstants;
import com.trycore.evmtracker.common.SecurityConstants;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "activities")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class Activity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @Column(name = "name", nullable = false, length = DomainConstants.ACTIVITY_NAME_MAX_LENGTH)
    @ToString.Include
    private String name;

    // LAZY avoids loading the whole project graph when only activity data is needed.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    /**
     * Who is responsible for the work. Informational: visibility is decided by the
     * owner of the parent project, so an assignment never widens access on its own.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_id")
    private User assignedTo;

    /** Budget At Completion (BAC): total planned budget for this activity. */
    @Column(name = "budget_at_completion", nullable = false,
            precision = DomainConstants.MONETARY_PRECISION, scale = DomainConstants.MONETARY_SCALE)
    private BigDecimal budgetAtCompletion;

    /** Planned progress from 0 to 100, used to derive Planned Value (PV). */
    @Column(name = "planned_progress_percentage", nullable = false,
            precision = DomainConstants.PERCENTAGE_PRECISION, scale = DomainConstants.PERCENTAGE_SCALE)
    private BigDecimal plannedProgressPercentage;

    /** Actual progress from 0 to 100, used to derive Earned Value (EV). */
    @Column(name = "actual_progress_percentage", nullable = false,
            precision = DomainConstants.PERCENTAGE_PRECISION, scale = DomainConstants.PERCENTAGE_SCALE)
    private BigDecimal actualProgressPercentage;

    /** Actual Cost (AC): cost incurred to date. */
    @Column(name = "actual_cost", nullable = false,
            precision = DomainConstants.MONETARY_PRECISION, scale = DomainConstants.MONETARY_SCALE)
    private BigDecimal actualCost;

    @CreatedBy
    @Column(name = "created_by", updatable = false, length = SecurityConstants.USERNAME_MAX_LENGTH)
    private String createdBy;

    /** Kept as created_at to preserve the published API field name. */
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedBy
    @Column(name = "last_modified_by", length = SecurityConstants.USERNAME_MAX_LENGTH)
    private String lastModifiedBy;

    @LastModifiedDate
    @Column(name = "last_modified_at")
    private LocalDateTime lastModifiedAt;
}
