package com.trycore.evmtracker.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** Covers the nested activity routes, including assignment and cross-project isolation. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Activity REST contract")
class ActivityControllerIntegrationTest {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String ACTIVITY_NAME = "Scripts de migración";
    private static final String RENAMED_ACTIVITY = "Scripts de migración v2";
    private static final long UNKNOWN_ID = 999_999L;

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
    private Long projectId;

    @BeforeEach
    void resetAndAuthenticate() throws Exception {
        projectRepository.deleteAll();
        adminToken = tokenFor(defaultUsersProperties.getAdmin());
        projectId = createProject("Proyecto con actividades");
    }

    @Test
    @DisplayName("POST creates an activity and returns a Location header")
    void createsActivity() throws Exception {
        mockMvc.perform(authenticated(post(activitiesPath(projectId)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(ACTIVITY_NAME, "1000.00", "50.00", "50.00", "400.00", null)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value(ACTIVITY_NAME))
                .andExpect(jsonPath("$.projectId").value(projectId))
                .andExpect(jsonPath("$.assignedUsername").doesNotExist())
                .andExpect(jsonPath("$.createdBy")
                        .value(defaultUsersProperties.getAdmin().getUsername()));
    }

    @Test
    @DisplayName("POST stores the assignee when one is provided")
    void createsActivityWithAssignee() throws Exception {
        Long gestorId = userRepository
                .findByUsernameIgnoreCase(defaultUsersProperties.getGestor().getUsername())
                .orElseThrow()
                .getId();

        mockMvc.perform(authenticated(post(activitiesPath(projectId)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(ACTIVITY_NAME, "1000.00", "50.00", "50.00", "400.00", gestorId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assignedUserId").value(gestorId))
                .andExpect(jsonPath("$.assignedUsername")
                        .value(defaultUsersProperties.getGestor().getUsername()));
    }

    @Test
    @DisplayName("POST with an unknown assignee returns 404")
    void rejectsUnknownAssignee() throws Exception {
        mockMvc.perform(authenticated(post(activitiesPath(projectId)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(ACTIVITY_NAME, "1000.00", "50.00", "50.00", "400.00", UNKNOWN_ID)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST with a percentage above 100 returns 400")
    void rejectsPercentageAboveHundred() throws Exception {
        mockMvc.perform(authenticated(post(activitiesPath(projectId)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(ACTIVITY_NAME, "1000.00", "150.00", "50.00", "400.00", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.plannedProgressPercentage").isNotEmpty());
    }

    @Test
    @DisplayName("GET lists the activities with their own EVM indicators")
    void listsActivitiesWithMetrics() throws Exception {
        createActivity("1000.00", "50.00", "50.00", "400.00");

        String responseBody = mockMvc.perform(authenticated(get(activitiesPath(projectId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", Matchers.hasSize(1)))
                .andReturn().getResponse().getContentAsString();

        // BAC 1000 at 50% with AC 400 gives PV = EV = 500 and CPI = 1.25.
        JsonNode metrics = objectMapper.readTree(responseBody).get(0).path("metrics");
        assertAmount("500.00", metrics.path("plannedValue"));
        assertAmount("500.00", metrics.path("earnedValue"));
        assertAmount("1.25", metrics.path("costPerformanceIndex"));
        assertEquals("Bajo presupuesto", metrics.path("costPerformanceStatusLabel").asText());
    }

    @Test
    @DisplayName("GET by id returns a single activity with its indicators")
    void readsActivityById() throws Exception {
        Long activityId = createActivity("1000.00", "50.00", "50.00", "400.00");

        mockMvc.perform(authenticated(get(activitiesPath(projectId) + "/" + activityId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(activityId))
                .andExpect(jsonPath("$.metrics.costPerformanceStatus").value("UNDER_BUDGET"));
    }

    @Test
    @DisplayName("PUT replaces the EVM inputs and recomputes the indicators")
    void updatesActivity() throws Exception {
        Long activityId = createActivity("1000.00", "50.00", "50.00", "400.00");

        mockMvc.perform(authenticated(put(activitiesPath(projectId) + "/" + activityId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(RENAMED_ACTIVITY, "2000.00", "60.00", "40.00", "900.00", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(RENAMED_ACTIVITY))
                .andExpect(jsonPath("$.lastModifiedBy")
                        .value(defaultUsersProperties.getAdmin().getUsername()));
    }

    @Test
    @DisplayName("DELETE removes the activity from the project")
    void deletesActivity() throws Exception {
        Long activityId = createActivity("1000.00", "50.00", "50.00", "400.00");

        mockMvc.perform(authenticated(delete(activitiesPath(projectId) + "/" + activityId)))
                .andExpect(status().isNoContent());

        mockMvc.perform(authenticated(get(activitiesPath(projectId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("an activity cannot be reached through a project it does not belong to")
    void rejectsActivityFromAnotherProject() throws Exception {
        Long activityId = createActivity("1000.00", "50.00", "50.00", "400.00");
        Long otherProjectId = createProject("Otro proyecto");

        mockMvc.perform(authenticated(get(activitiesPath(otherProjectId) + "/" + activityId)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("listing activities of an unknown project returns 404")
    void rejectsUnknownProject() throws Exception {
        mockMvc.perform(authenticated(get(activitiesPath(UNKNOWN_ID))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a GESTOR cannot add activities to a project owned by someone else")
    void gestorCannotAddActivitiesToForeignProject() throws Exception {
        String gestorToken = tokenFor(defaultUsersProperties.getGestor());

        mockMvc.perform(post(activitiesPath(projectId))
                        .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(ACTIVITY_NAME, "1000.00", "50.00", "50.00", "400.00", null)))
                .andExpect(status().isNotFound());
    }

    private String activitiesPath(Long owningProjectId) {
        return ProjectController.PROJECTS_PATH + "/" + owningProjectId + "/activities";
    }

    private void assertAmount(String expected, JsonNode actualNode) {
        assertEquals(0, new BigDecimal(expected).compareTo(actualNode.decimalValue()),
                "expected %s but found %s".formatted(expected, actualNode.asText()));
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken);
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

    private Long createActivity(String budgetAtCompletion,
                                String plannedProgressPercentage,
                                String actualProgressPercentage,
                                String actualCost) throws Exception {
        String responseBody = mockMvc.perform(authenticated(post(activitiesPath(projectId)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activityBody(ACTIVITY_NAME, budgetAtCompletion, plannedProgressPercentage,
                                actualProgressPercentage, actualCost, null)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(responseBody).path("id").asLong();
    }

    private Long createProject(String name) throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name(name)
                .description("Creado por el test de integración")
                .build());

        String responseBody = mockMvc.perform(authenticated(post(ProjectController.PROJECTS_PATH))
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
