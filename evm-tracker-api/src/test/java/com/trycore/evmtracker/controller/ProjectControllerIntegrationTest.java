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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trycore.evmtracker.dto.request.ActivityRequestDTO;
import com.trycore.evmtracker.dto.request.ProjectRequestDTO;
import com.trycore.evmtracker.repository.ProjectRepository;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Project REST contract")
class ProjectControllerIntegrationTest {

    private static final String PROJECT_NAME = "Core Banking Migration";
    private static final String RENAMED_PROJECT_NAME = "Core Banking Migration - Phase 2";
    private static final String PROJECT_DESCRIPTION = "Migration of the legacy core banking platform";
    private static final String ACTIVITY_NAME = "Data migration scripts";
    private static final long UNKNOWN_PROJECT_ID = 999_999L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    @BeforeEach
    void resetDatabase() {
        projectRepository.deleteAll();
    }

    @Test
    @DisplayName("POST returns 201, a Location header and the created project")
    void createsProject() throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name(PROJECT_NAME)
                .description(PROJECT_DESCRIPTION)
                .build());

        mockMvc.perform(post(ProjectController.PROJECTS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value(PROJECT_NAME))
                .andExpect(jsonPath("$.description").value(PROJECT_DESCRIPTION))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.activities").isEmpty());
    }

    @Test
    @DisplayName("POST with a blank name returns 400 with the offending field")
    void rejectsBlankProjectName() throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name("  ")
                .description(PROJECT_DESCRIPTION)
                .build());

        mockMvc.perform(post(ProjectController.PROJECTS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.path").value(ProjectController.PROJECTS_PATH))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.errors.name").isNotEmpty());
    }

    @Test
    @DisplayName("POST with a malformed body returns 400 without leaking parser detail")
    void rejectsMalformedBody() throws Exception {
        mockMvc.perform(post(ProjectController.PROJECTS_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is missing or malformed"))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    @DisplayName("GET returns an empty list when no project exists")
    void listsNoProjects() throws Exception {
        mockMvc.perform(get(ProjectController.PROJECTS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("GET returns each project with consolidated EVM indicators")
    void listsProjectsWithConsolidatedMetrics() throws Exception {
        Long projectId = createProject();
        // BAC 1000, both progresses at 50% and AC 400 gives PV = EV = 500 and CPI = 1.25.
        createActivity(projectId, "1000.00", "50.00", "50.00", "400.00");

        String responseBody = mockMvc.perform(get(ProjectController.PROJECTS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].activities", Matchers.hasSize(1)))
                .andReturn().getResponse().getContentAsString();

        JsonNode consolidated = objectMapper.readTree(responseBody).get(0).path("consolidatedMetrics");

        assertConsolidatedMetrics(consolidated);
    }

    @Test
    @DisplayName("GET by id exposes an undefined index as null rather than zero")
    void reportsUndefinedIndexAsNull() throws Exception {
        Long projectId = createProject();
        // Progress earned with zero cost makes CPI mathematically undefined.
        createActivity(projectId, "1000.00", "50.00", "40.00", "0.00");

        String responseBody = mockMvc.perform(get(ProjectController.PROJECTS_PATH + "/" + projectId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode metrics = objectMapper.readTree(responseBody).path("consolidatedMetrics");

        assertTrue(metrics.path("costPerformanceIndex").isNull(), "CPI must be null, not zero");
        assertTrue(metrics.path("estimateAtCompletion").isNull(), "EAC must be null when CPI is undefined");
        assertEquals("No calculable", metrics.path("costPerformanceStatusLabel").asText());
        assertAmount("0.80", metrics.path("schedulePerformanceIndex"));
    }

    @Test
    @DisplayName("GET by an unknown id returns a structured 404")
    void returnsNotFoundForUnknownProject() throws Exception {
        mockMvc.perform(get(ProjectController.PROJECTS_PATH + "/" + UNKNOWN_PROJECT_ID))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Project %d was not found".formatted(UNKNOWN_PROJECT_ID)))
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    @DisplayName("GET with a non-numeric id returns 400 instead of a server error")
    void returnsBadRequestForNonNumericId() throws Exception {
        mockMvc.perform(get(ProjectController.PROJECTS_PATH + "/not-a-number"))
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

        mockMvc.perform(put(ProjectController.PROJECTS_PATH + "/" + projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(projectId))
                .andExpect(jsonPath("$.name").value(RENAMED_PROJECT_NAME));
    }

    @Test
    @DisplayName("PUT on an unknown project returns 404")
    void rejectsUpdateOfUnknownProject() throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name(RENAMED_PROJECT_NAME)
                .description(PROJECT_DESCRIPTION)
                .build());

        mockMvc.perform(put(ProjectController.PROJECTS_PATH + "/" + UNKNOWN_PROJECT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("DELETE removes the project and its activities")
    void deletesProjectWithItsActivities() throws Exception {
        Long projectId = createProject();
        createActivity(projectId, "1000.00", "50.00", "50.00", "400.00");

        mockMvc.perform(delete(ProjectController.PROJECTS_PATH + "/" + projectId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(ProjectController.PROJECTS_PATH + "/" + projectId))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("DELETE on an unknown project returns 404")
    void rejectsDeleteOfUnknownProject() throws Exception {
        mockMvc.perform(delete(ProjectController.PROJECTS_PATH + "/" + UNKNOWN_PROJECT_ID))
                .andExpect(status().isNotFound());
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

    private Long createProject() throws Exception {
        String requestBody = objectMapper.writeValueAsString(ProjectRequestDTO.builder()
                .name(PROJECT_NAME)
                .description(PROJECT_DESCRIPTION)
                .build());

        String responseBody = mockMvc.perform(post(ProjectController.PROJECTS_PATH)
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

        mockMvc.perform(post(ProjectController.PROJECTS_PATH + "/" + projectId + "/activities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated());
    }
}
