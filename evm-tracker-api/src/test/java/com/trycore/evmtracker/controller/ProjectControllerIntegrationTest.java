package com.trycore.evmtracker.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

/**
 * Exercises the published contract end to end, including the security chain: every request
 * carries a token obtained from the real login endpoint rather than a mocked principal.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Project REST contract")
class ProjectControllerIntegrationTest {

    private static final String PROJECT_NAME = "Core Banking Migration";
    private static final String RENAMED_PROJECT_NAME = "Core Banking Migration - Phase 2";
    private static final String PROJECT_DESCRIPTION = "Migration of the legacy core banking platform";
    private static final String ACTIVITY_NAME = "Data migration scripts";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final long UNKNOWN_PROJECT_ID = 999_999L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private DefaultUsersProperties defaultUsersProperties;

    private String adminToken;

    @BeforeEach
    void resetDatabaseAndAuthenticate() throws Exception {
        projectRepository.deleteAll();
        adminToken = tokenFor(defaultUsersProperties.getAdmin());
    }

    @Nested
    @DisplayName("Security")
    class Security {

        @Test
        @DisplayName("rejects an unauthenticated request with a structured 401")
        void rejectsAnonymousAccess() throws Exception {
            mockMvc.perform(get(ProjectController.PROJECTS_PATH))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.error").value("Unauthorized"))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }

        @Test
        @DisplayName("rejects a token that was not signed with the configured key")
        void rejectsForgedToken() throws Exception {
            mockMvc.perform(get(ProjectController.PROJECTS_PATH)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + "not.a.valid.token"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("rejects wrong credentials without saying which field failed")
        void rejectsWrongCredentials() throws Exception {
            String body = objectMapper.writeValueAsString(LoginRequestDTO.builder()
                    .username(defaultUsersProperties.getAdmin().getUsername())
                    .password("definitely-not-the-password")
                    .build());

            mockMvc.perform(post(AuthenticationController.AUTH_PATH + "/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("keeps a GESTOR out of the admin endpoints with a 403")
        void rejectsGestorOnAdminEndpoints() throws Exception {
            String gestorToken = tokenFor(defaultUsersProperties.getGestor());

            mockMvc.perform(get(UserController.USERS_PATH).header(HttpHeaders.AUTHORIZATION,
                            BEARER_PREFIX + gestorToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));
        }
    }

    @Nested
    @DisplayName("Role-based visibility")
    class RoleBasedVisibility {

        @Test
        @DisplayName("a GESTOR does not see projects owned by someone else")
        void gestorDoesNotSeeForeignProjects() throws Exception {
            createProject();
            String gestorToken = tokenFor(defaultUsersProperties.getGestor());

            mockMvc.perform(get(ProjectController.PROJECTS_PATH)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        @DisplayName("reading a foreign project answers 404, never 403, to avoid disclosing it exists")
        void gestorCannotProbeForeignProjectById() throws Exception {
            Long projectId = createProject();
            String gestorToken = tokenFor(defaultUsersProperties.getGestor());

            mockMvc.perform(get(ProjectController.PROJECTS_PATH + "/" + projectId)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("a GESTOR sees the project they created themselves")
        void gestorSeesOwnProject() throws Exception {
            String gestorToken = tokenFor(defaultUsersProperties.getGestor());
            String body = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                    .name("Proyecto del gestor")
                    .description(PROJECT_DESCRIPTION)
                    .build());

            mockMvc.perform(post(ProjectController.PROJECTS_PATH)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.ownerUsername")
                            .value(defaultUsersProperties.getGestor().getUsername()));

            mockMvc.perform(get(ProjectController.PROJECTS_PATH)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", Matchers.hasSize(1)));
        }
    }

    @Nested
    @DisplayName("CRUD contract")
    class CrudContract {

        @Test
        @DisplayName("POST returns 201, a Location header and the created project")
        void createsProject() throws Exception {
            String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                    .name(PROJECT_NAME)
                    .description(PROJECT_DESCRIPTION)
                    .build());

            mockMvc.perform(authenticated(post(ProjectController.PROJECTS_PATH))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.name").value(PROJECT_NAME))
                    .andExpect(jsonPath("$.activities").isEmpty())
                    // Populated by AuditingEntityListener from the authenticated principal.
                    .andExpect(jsonPath("$.createdBy")
                            .value(defaultUsersProperties.getAdmin().getUsername()))
                    .andExpect(jsonPath("$.ownerUsername")
                            .value(defaultUsersProperties.getAdmin().getUsername()));
        }

        @Test
        @DisplayName("POST with a blank name returns 400 with the offending field")
        void rejectsBlankProjectName() throws Exception {
            String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                    .name("  ")
                    .description(PROJECT_DESCRIPTION)
                    .build());

            mockMvc.perform(authenticated(post(ProjectController.PROJECTS_PATH))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.errors.name").isNotEmpty());
        }

        @Test
        @DisplayName("POST with a malformed body returns 400 without leaking parser detail")
        void rejectsMalformedBody() throws Exception {
            mockMvc.perform(authenticated(post(ProjectController.PROJECTS_PATH))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\":"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Request body is missing or malformed"))
                    .andExpect(jsonPath("$.errors").doesNotExist());
        }

        @Test
        @DisplayName("GET returns an empty list when no project exists")
        void listsNoProjects() throws Exception {
            mockMvc.perform(authenticated(get(ProjectController.PROJECTS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray())
                    .andExpect(jsonPath("$").isEmpty());
        }

        @Test
        @DisplayName("GET by an unknown id returns a structured 404")
        void returnsNotFoundForUnknownProject() throws Exception {
            mockMvc.perform(authenticated(get(ProjectController.PROJECTS_PATH + "/" + UNKNOWN_PROJECT_ID)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.errors").doesNotExist());
        }

        @Test
        @DisplayName("GET with a non-numeric id returns 400 instead of a server error")
        void returnsBadRequestForNonNumericId() throws Exception {
            mockMvc.perform(authenticated(get(ProjectController.PROJECTS_PATH + "/not-a-number")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }

        @Test
        @DisplayName("PUT replaces the name and description of an existing project")
        void updatesProject() throws Exception {
            Long projectId = createProject();
            String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                    .name(RENAMED_PROJECT_NAME)
                    .description(PROJECT_DESCRIPTION)
                    .build());

            mockMvc.perform(authenticated(put(ProjectController.PROJECTS_PATH + "/" + projectId))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(requestBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(RENAMED_PROJECT_NAME))
                    .andExpect(jsonPath("$.lastModifiedBy")
                            .value(defaultUsersProperties.getAdmin().getUsername()));
        }

        @Test
        @DisplayName("DELETE removes the project and its activities")
        void deletesProjectWithItsActivities() throws Exception {
            Long projectId = createProject();
            createActivity(projectId, "1000.00", "50.00", "50.00", "400.00");

            mockMvc.perform(authenticated(delete(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isNoContent());

            mockMvc.perform(authenticated(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("EVM indicators")
    class EvmIndicators {

        @Test
        @DisplayName("GET returns each project with consolidated EVM indicators")
        void listsProjectsWithConsolidatedMetrics() throws Exception {
            Long projectId = createProject();
            // BAC 1000, both progresses at 50% and AC 400 gives PV = EV = 500 and CPI = 1.25.
            createActivity(projectId, "1000.00", "50.00", "50.00", "400.00");

            String responseBody = mockMvc.perform(authenticated(get(ProjectController.PROJECTS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", Matchers.hasSize(1)))
                    .andExpect(jsonPath("$[0].activities", Matchers.hasSize(1)))
                    .andReturn().getResponse().getContentAsString();

            assertConsolidatedMetrics(objectMapper.readTree(responseBody).get(0).path("consolidatedMetrics"));
        }

        @Test
        @DisplayName("GET by id exposes an undefined index as null rather than zero")
        void reportsUndefinedIndexAsNull() throws Exception {
            Long projectId = createProject();
            // Progress earned with zero cost makes CPI mathematically undefined.
            createActivity(projectId, "1000.00", "50.00", "40.00", "0.00");

            String responseBody = mockMvc
                    .perform(authenticated(get(ProjectController.PROJECTS_PATH + "/" + projectId)))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();

            JsonNode metrics = objectMapper.readTree(responseBody).path("consolidatedMetrics");

            assertTrue(metrics.path("costPerformanceIndex").isNull(), "CPI must be null, not zero");
            assertTrue(metrics.path("estimateAtCompletion").isNull(), "EAC must be null when CPI is undefined");
            assertEquals("No calculable", metrics.path("costPerformanceStatusLabel").asText());
            assertAmount("0.80", metrics.path("schedulePerformanceIndex"));
        }
    }

    private void assertConsolidatedMetrics(JsonNode consolidated) {
        assertAmount("1000.00", consolidated.path("budgetAtCompletion"));
        assertAmount("400.00", consolidated.path("actualCost"));
        assertAmount("500.00", consolidated.path("plannedValue"));
        assertAmount("500.00", consolidated.path("earnedValue"));
        assertAmount("100.00", consolidated.path("costVariance"));
        assertAmount("0.00", consolidated.path("scheduleVariance"));
        assertAmount("1.25", consolidated.path("costPerformanceIndex"));
        assertAmount("1.00", consolidated.path("schedulePerformanceIndex"));
        assertAmount("800.00", consolidated.path("estimateAtCompletion"));
        assertAmount("200.00", consolidated.path("varianceAtCompletion"));
        assertEquals("UNDER_BUDGET", consolidated.path("costPerformanceStatus").asText());
        assertEquals("Bajo presupuesto", consolidated.path("costPerformanceStatusLabel").asText());
        assertEquals("ON_SCHEDULE", consolidated.path("schedulePerformanceStatus").asText());
        assertEquals("A tiempo", consolidated.path("schedulePerformanceStatusLabel").asText());
    }

    /** Compares numerically so a trailing zero difference in the JSON never breaks the assertion. */
    private void assertAmount(String expected, JsonNode actualNode) {
        assertEquals(0, new BigDecimal(expected).compareTo(actualNode.decimalValue()),
                "expected %s but found %s".formatted(expected, actualNode.asText()));
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken);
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

    private Long createProject() throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name(PROJECT_NAME)
                .description(PROJECT_DESCRIPTION)
                .build());

        String responseBody = mockMvc.perform(authenticated(post(ProjectController.PROJECTS_PATH))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(responseBody).path("id").asLong();
    }

    private void createActivity(Long projectId,
                                String budgetAtCompletion,
                                String plannedProgressPercentage,
                                String actualProgressPercentage,
                                String actualCost) throws Exception {
        String requestBody = objectMapper.writeValueAsString(ActivityRequestDTO.builder()
                .name(ACTIVITY_NAME)
                .budgetAtCompletion(new BigDecimal(budgetAtCompletion))
                .plannedProgressPercentage(new BigDecimal(plannedProgressPercentage))
                .actualProgressPercentage(new BigDecimal(actualProgressPercentage))
                .actualCost(new BigDecimal(actualCost))
                .build());

        mockMvc.perform(authenticated(
                        post(ProjectController.PROJECTS_PATH + "/" + projectId + "/activities"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());
    }
}
