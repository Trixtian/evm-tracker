package com.trycore.evmtracker.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trycore.evmtracker.entity.Activity;

@Repository
public interface ActivityRepository extends JpaRepository<Activity, Long> {

    // The assignee is part of every activity response, so it travels with the query.
    @EntityGraph(attributePaths = "assignedTo")
    List<Activity> findByProjectId(Long projectId);

    /** What a collaborator is allowed to see inside a project they do not own. */
    @EntityGraph(attributePaths = "assignedTo")
    List<Activity> findByProjectIdAndAssignedToId(Long projectId, Long assignedToId);

    /** Backs the collaborator branch of ProjectAccessPolicy. */
    boolean existsByProjectIdAndAssignedToId(Long projectId, Long assignedToId);

    // Ownership check for nested routes: an activity must belong to the project in the path.
    Optional<Activity> findByIdAndProjectId(Long id, Long projectId);
}
