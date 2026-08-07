package com.trycore.evmtracker.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.trycore.evmtracker.entity.Project;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    // EVM indicators aggregate every activity and every response names the owner, so both are
    // fetched with the project: otherwise each row would trigger an extra query for its owner.
    @EntityGraph(attributePaths = {"activities", "owner"})
    List<Project> findAllBy();

    /**
     * Visibility scope of a GESTOR: the projects they own, plus the ones where they hold at
     * least one assigned activity. The membership test is an EXISTS rather than a join so a
     * user with several activities in the same project still yields a single row.
     */
    @EntityGraph(attributePaths = {"activities", "owner"})
    @Query("""
            select p from Project p
            where p.owner.id = :userId
               or exists (
                    select 1 from Activity a
                    where a.project = p and a.assignedTo.id = :userId
               )
            """)
    List<Project> findAllVisibleTo(@Param("userId") Long userId);

    @EntityGraph(attributePaths = {"activities", "owner"})
    Optional<Project> findWithActivitiesById(Long id);
}
