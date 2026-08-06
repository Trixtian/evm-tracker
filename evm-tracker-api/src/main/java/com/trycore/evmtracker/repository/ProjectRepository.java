package com.trycore.evmtracker.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.trycore.evmtracker.entity.Project;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    // EVM indicators aggregate every activity, so the graph is fetched eagerly here to avoid N+1 queries.
    @EntityGraph(attributePaths = "activities")
    List<Project> findAllBy();

    @EntityGraph(attributePaths = "activities")
    Optional<Project> findWithActivitiesById(Long id);

    boolean existsByNameIgnoreCase(String name);
}
