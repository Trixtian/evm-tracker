package com.trycore.evmtracker.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.CreationTimestamp;

import com.trycore.evmtracker.common.DomainConstants;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@Entity
@Table(name = "projects")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
// Identity-based equality and a relation-free toString prevent infinite
// recursion across the bidirectional Project <-> Activity association.
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(onlyExplicitlyIncluded = true)
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @Column(name = "name", nullable = false, length = DomainConstants.PROJECT_NAME_MAX_LENGTH)
    @ToString.Include
    private String name;

    @Column(name = "description", length = DomainConstants.PROJECT_DESCRIPTION_MAX_LENGTH)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Activity> activities = new ArrayList<>();

    /** Keeps both sides of the association in sync so cascading persists the child. */
    public void addActivity(Activity activity) {
        activities.add(activity);
        activity.setProject(this);
    }

    /** Detaching the child triggers orphan removal on flush. */
    public void removeActivity(Activity activity) {
        activities.remove(activity);
        activity.setProject(null);
    }
}
