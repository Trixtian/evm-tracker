package com.trycore.evmtracker.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trycore.evmtracker.config.DefaultUsersProperties;
import com.trycore.evmtracker.dto.request.ActivityRequestDTO;
import com.trycore.evmtracker.dto.request.LoginRequestDTO;
import com.trycore.evmtracker.dto.request.ProjectRequestDTO;
import com.trycore.evmtracker.repository.ProjectRepository;
import com.trycore.evmtracker.repository.UserRepository;

/**
 * The collaboration rules: a GESTOR assigned to work inside a project owned by somebody else
 * reads the project header, sees only their own activities, and cannot touch the rest.
 *
 * The fixture is always the same: the ADMIN owns a project with two activities, one of which
 * is assigned to the GESTOR.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Collaborator access")
class CollaboratorAccessIntegrationTest {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String MINE = "Actividad asignada al gestor";
    private static final String NOT_MINE = "Actividad de otra persona";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DefaultUsersProperties defaultUsersProperties;

    private String adminToken;
    private String gestorToken;
    private Long gestorId;
    private Long projectId;
    private Long myActivityId;
    private Long foreignActivityId;

    @BeforeEach
    void buildFixture() throws Exception {
        projectRepository.deleteAll();

        adminToken = tokenFor(defaultUsersProperties.getAdmin());
        gestorToken = tokenFor(defaultUsersProperties.getGestor());
        gestorId = userRepository
                .findByUsernameIgnoreCase(defaultUsersProperties.getGestor().getUsername())
                .orElseThrow()
                .getId();

        projectId = createProjectAsAdmin();
        myActivityId = createActivityAsAdmin(MINE, "1000.00", "50.00", "50.00", "400.00", gestorId);
        foreignActivityId = createActivityAsAdmin(NOT_MINE, "2000.00", "50.00", "25.00", "900.00", null);
    }

    @Nested
    @DisplayName("Project visibility")
    class ProjectVisibility {

        @Test
        @DisplayName("the project appears in the collaborator's list even though they do not own it")
        void collaboratorSeesTheProject() throws Exception {
            mockMvc.perform(asGestor(get(ProjectController.PROJECTS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", Matchers.hasSize(1)))
                    .andExpect(jsonPath("$[0].id").value(projectId))
                    .andExpect(jsonPath("$[0].accessLevel").value("COLLABORATOR"))
                    .andExpect(jsonPath("$[0].canManageProject").value(false))
                    // The project header still names the owner, as agreed.
                    .andExpect(jsonPath("$[0].ownerUsername")
                            .value(defaultUsersProperties.getAdmin().getUsername()));
        }

        @Test
        @DisplayName("the owner keeps full control of the same project")
        void ownerKeepsFullControl() throws Exception {
            mockMvc.perform(asAdmin(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessLevel").value("ADMINISTRATOR"))
                    .andExpect(jsonPath("$.canManageProject").value(true))
                    .andExpect(jsonPath("$.activities", Matchers.hasSize(2)));
        }

        @Test
        @DisplayName("a GESTOR with no assigned activity still gets 404, not a listing")
        void unassignedGestorSeesNothing() throws Exception {
            // Handing the activity back to the admin removes the only reason for access.
            reassign(myActivityId, null);

            mockMvc.perform(asGestor(get(ProjectController.PROJECTS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isEmpty());

            mockMvc.perform(asGestor(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Activity visibility")
    class ActivityVisibility {

        @Test
        @DisplayName("the collaborator only sees the activity assigned to them")
        void collaboratorOnlySeesOwnActivities() throws Exception {
            mockMvc.perform(asGestor(get(activitiesPath())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", Matchers.hasSize(1)))
                    .andExpect(jsonPath("$[0].name").value(MINE));
        }

        @Test
        @DisplayName("the project detail hides the activities of other people")
        void projectDetailHidesForeignActivities() throws Exception {
            mockMvc.perform(asGestor(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activities", Matchers.hasSize(1)))
                    .andExpect(jsonPath("$.activities[0].name").value(MINE));
        }

        @Test
        @DisplayName("the consolidated indicators describe only the activities on screen")
        void metricsCoverOnlyVisibleActivities() throws Exception {
            String responseBody = mockMvc
                    .perform(asGestor(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            // Only the assigned activity counts: BAC 1000 at 50% with AC 400 gives CPI 1.25.
            // Including the hidden one would show BAC 3000 and leak the size of the other work.
            JsonNode metrics = objectMapper.readTree(responseBody).path("consolidatedMetrics");
            assertAmount("1000.00", metrics.path("budgetAtCompletion"));
            assertAmount("400.00", metrics.path("actualCost"));
            assertAmount("500.00", metrics.path("earnedValue"));
            assertAmount("1.25", metrics.path("costPerformanceIndex"));
        }

        @Test
        @DisplayName("reading somebody else's activity is refused with 403, not silently allowed")
        void cannotReadForeignActivity() throws Exception {
            mockMvc.perform(asGestor(get(activitiesPath() + "/" + foreignActivityId)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }
    }

    @Nested
    @DisplayName("Write permissions")
    class WritePermissions {

        @Test
        @DisplayName("the collaborator updates the activity assigned to them")
        void canUpdateOwnActivity() throws Exception {
            mockMvc.perform(asGestor(put(activitiesPath() + "/" + myActivityId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(activityBody(MINE, "1000.00", "60.00", "70.00", "500.00", gestorId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.lastModifiedBy")
                            .value(defaultUsersProperties.getGestor().getUsername()))
                    .andExpect(jsonPath("$.assignedUsername")
                            .value(defaultUsersProperties.getGestor().getUsername()));
        }

        @Test
        @DisplayName("the collaborator cannot update an activity assigned to somebody else")
        void cannotUpdateForeignActivity() throws Exception {
            mockMvc.perform(asGestor(put(activitiesPath() + "/" + foreignActivityId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(activityBody(NOT_MINE, "2000.00", "90.00", "90.00", "100.00", null)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("the collaborator cannot rename the project")
        void cannotUpdateProject() throws Exception {
            String body = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                    .name("Nombre secuestrado")
                    .description("No debería poder")
                    .build());

            mockMvc.perform(asGestor(put(ProjectController.PROJECTS_PATH + "/" + projectId))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }

        @Test
        @DisplayName("the collaborator cannot delete the project")
        void cannotDeleteProject() throws Exception {
            mockMvc.perform(asGestor(delete(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("the collaborator cannot delete an activity, not even their own")
        void cannotDeleteOwnActivity() throws Exception {
            mockMvc.perform(asGestor(delete(activitiesPath() + "/" + myActivityId)))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("an activity created by a collaborator without an assignee is given to them")
        void createdActivityDefaultsToTheCollaborator() throws Exception {
            mockMvc.perform(asGestor(post(activitiesPath()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(activityBody("Trabajo nuevo", "500.00", "10.00", "10.00", "50.00", null)))
                    .andExpect(status().isCreated())
                    // Otherwise the collaborator would create work they immediately cannot see.
                    .andExpect(jsonPath("$.assignedUsername")
                            .value(defaultUsersProperties.getGestor().getUsername()));

            mockMvc.perform(asGestor(get(activitiesPath())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", Matchers.hasSize(2)));
        }

        @Test
        @DisplayName("handing over the last assigned activity ends the collaboration")
        void reassigningAwayRemovesAccess() throws Exception {
            mockMvc.perform(asGestor(put(activitiesPath() + "/" + myActivityId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(activityBody(MINE, "1000.00", "50.00", "50.00", "400.00", null)))
                    .andExpect(status().isOk());

            mockMvc.perform(asGestor(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isNotFound());
        }
    }

    private String activitiesPath() {
        return ProjectController.PROJECTS_PATH + "/" + projectId + "/activities";
    }

    private void assertAmount(String expected, JsonNode actualNode) {
        assertEquals(0, new BigDecimal(expected).compareTo(actualNode.decimalValue()),
                "expected %s but found %s".formatted(expected, actualNode.asText()));
    }

    private MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken);
    }

    private MockHttpServletRequestBuilder asGestor(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken);
    }

    private void reassign(Long activityId, Long newAssigneeId) throws Exception {
        mockMvc.perform(asAdmin(put(activitiesPath() + "/" + activityId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(MINE, "1000.00", "50.00", "50.00", "400.00", newAssigneeId)))
                .andExpect(status().isOk());
    }

    private String activityBody(String name,
                                String budgetAtCompletion,
                                String plannedProgressPercentage,
                                String actualProgressPercentage,
                                String actualCost,
                                Long assignedUserId) throws Exception {
        return objectMapper.writeValueAsString(ActivityRequestDTO.builder()
                .name(name)
                .budgetAtCompletion(new BigDecimal(budgetAtCompletion))
                .plannedProgressPercentage(new BigDecimal(plannedProgressPercentage))
                .actualProgressPercentage(new BigDecimal(actualProgressPercentage))
                .actualCost(new BigDecimal(actualCost))
                .assignedUserId(assignedUserId)
                .build());
    }

    private Long createActivityAsAdmin(String name,
                                       String budgetAtCompletion,
                                       String plannedProgressPercentage,
                                       String actualProgressPercentage,
                                       String actualCost,
                                       Long assignedUserId) throws Exception {
        String responseBody = mockMvc.perform(asAdmin(post(activitiesPath()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(name, budgetAtCompletion, plannedProgressPercentage,
                                actualProgressPercentage, actualCost, assignedUserId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(responseBody).path("id").asLong();
    }

    private Long createProjectAsAdmin() throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name("Proyecto del administrador")
                .description("El gestor solo colabora en una de sus actividades")
                .build());

        String responseBody = mockMvc.perform(asAdmin(post(ProjectController.PROJECTS_PATH))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(responseBody).path("id").asLong();
    }

    private String tokenFor(DefaultUsersProperties.Credentials credentials) throws Exception {
        String requestBody = objectMapper.writeValueAsString(LoginRequestDTO.builder()
                .username(credentials.getUsername())
                .password(credentials.getPassword())
                .build());

        String responseBody = mockMvc.perform(post(AuthenticationController.AUTH_PATH + "/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(responseBody).path("token").asText();
    }
}
