package com.trycore.evmtracker.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import com.trycore.evmtracker.common.DomainConstants;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
