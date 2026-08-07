package com.trycore.evmtracker.config;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.repository.ProjectRepository;

/**
 * Runs with the demo seeding switched on and against its own in-memory database, so the
 * dataset never leaks into the other integration tests.
 */
@SpringBootTest(properties = {
    "evm.demo-data.enabled=true",
    "spring.datasource.url=jdbc:h2:mem:evmtracker-demo;DB_CLOSE_DELAY=-1;MODE=PostgreSQL"
})
@ActiveProfiles("test")
// Keeps the persistence context open while the assertions walk the object graph.
@Transactional
@DisplayName("DemoDataInitializer")
class DemoDataInitializerTest {

    private static final int EXPECTED_PROJECT_COUNT = 5;
    private static final int EXPECTED_ACTIVITY_COUNT = 10;
    private static final String EMPTY_PROJECT_NAME = "Modernización del datawarehouse";

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private DemoDataInitializer demoDataInitializer;

    @Autowired
    private DefaultUsersProperties defaultUsersProperties;

    @Test
    @DisplayName("seeds five projects and ten activities on an empty database")
    void seedsDemoDataset() {
        List<Project> projects = projectRepository.findAllBy();

        int activityCount = projects.stream().mapToInt(project -> project.getActivities().size()).sum();

        assertAll(
                () -> assertEquals(EXPECTED_PROJECT_COUNT, projects.size()),
                () -> assertEquals(EXPECTED_ACTIVITY_COUNT, activityCount));
    }

    @Test
    @DisplayName("assigns every demo project to the bootstrap ADMIN account")
    void assignsEverythingToAdmin() {
        String adminUsername = defaultUsersProperties.getAdmin().getUsername();

        assertTrue(projectRepository.findAllBy().stream()
                        .allMatch(project -> adminUsername.equals(project.getOwner().getUsername())),
                "every demo project must be owned by the ADMIN account");
    }

    @Test
    @DisplayName("includes a project without activities to exercise the neutral-index case")
    void includesAnEmptyProject() {
        Project emptyProject = projectRepository.findAllBy().stream()
                .filter(project -> EMPTY_PROJECT_NAME.equals(project.getName()))
                .findFirst()
                .orElseThrow();

        assertTrue(emptyProject.getActivities().isEmpty());
    }

    @Test
    @DisplayName("is idempotent: running again does not duplicate the dataset")
    void doesNotSeedTwice() {
        long countBefore = projectRepository.count();

        demoDataInitializer.run(null);

        assertEquals(countBefore, projectRepository.count());
    }
}
