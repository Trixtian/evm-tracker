package com.trycore.evmtracker.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.trycore.evmtracker.dto.request.ActivityRequestDTO;
import com.trycore.evmtracker.dto.response.ActivityEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ActivityResponseDTO;
import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;
import com.trycore.evmtracker.service.ActivityService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(value = ActivityController.ACTIVITIES_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Activities", description = "Activities of a project and their Earned Value indicators")
public class ActivityController {

    static final String ACTIVITIES_PATH = "/api/v1/projects/{projectId}/activities";

    private static final String ACTIVITY_ID_PATH = "/{activityId}";
    private static final String PROJECT_ID_DESCRIPTION = "Identifier of the owning project";
    private static final String ACTIVITY_ID_DESCRIPTION = "Identifier of the activity";
    private static final String PROJECT_ID_EXAMPLE = "1";
    private static final String ACTIVITY_ID_EXAMPLE = "10";
    private static final String INVALID_BODY_DESCRIPTION =
            "A required EVM field is missing, negative, or a percentage falls outside 0 to 100";
    private static final String PROJECT_NOT_FOUND_DESCRIPTION = "No project exists with that identifier";
    private static final String ACTIVITY_NOT_FOUND_DESCRIPTION =
            "No activity with that identifier belongs to the given project";
    private static final String NOT_ASSIGNED_DESCRIPTION =
            "The caller only collaborates on this project, and this activity is assigned to "
                    + "somebody else";
    private static final String CANNOT_DELETE_DESCRIPTION =
            "Only the owner of the project or an administrator can delete an activity";

    private final ActivityService activityService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add an activity to a project",
            description = "Registers an activity with the four EVM inputs: budget at completion, "
                    + "planned progress, actual progress and actual cost. "
                    + "The owning project is taken from the path, not from the body.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Activity created; the Location header points to it",
                    content = @Content(schema = @Schema(implementation = ActivityResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = INVALID_BODY_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = PROJECT_NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public ResponseEntity<ActivityResponseDTO> create(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId,
            @Valid @RequestBody ActivityRequestDTO request) {
        ActivityResponseDTO createdActivity = activityService.create(projectId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path(ACTIVITY_ID_PATH)
                .buildAndExpand(createdActivity.getId())
                .toUri();
        return ResponseEntity.created(location).body(createdActivity);
    }

    @GetMapping
    @Operation(summary = "List the activities of a project with their EVM indicators",
            description = "Returns every activity of the project for its owner and for an ADMIN, "
                    + "each one carrying its own PV, EV, CV, SV, CPI, SPI, EAC and VAC. "
                    + "A collaborator only receives the activities assigned to them.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activities returned, possibly an empty list",
                    content = @Content(array = @ArraySchema(
                            schema = @Schema(implementation = ActivityEvmResponseDTO.class)))),
            @ApiResponse(responseCode = "404", description = PROJECT_NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public List<ActivityEvmResponseDTO> findAllByProject(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId) {
        return activityService.findAllByProject(projectId);
    }

    @GetMapping(ACTIVITY_ID_PATH)
    @Operation(summary = "Get one activity with its EVM indicators",
            description = "Returns a single activity of the project. An index reported as null means "
                    + "the underlying division was mathematically undefined.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activity found",
                    content = @Content(schema = @Schema(implementation = ActivityEvmResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "An identifier in the path is not a number",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = NOT_ASSIGNED_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = ACTIVITY_NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public ActivityEvmResponseDTO findById(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId,
            @Parameter(description = ACTIVITY_ID_DESCRIPTION, example = ACTIVITY_ID_EXAMPLE)
            @PathVariable Long activityId) {
        return activityService.findById(projectId, activityId);
    }

    @PutMapping(value = ACTIVITY_ID_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update an activity",
            description = "Replaces the name, the four EVM inputs and the assignee of an existing "
                    + "activity. The activity cannot be moved to a different project. A collaborator "
                    + "may only update the activities assigned to them, and handing one over ends "
                    + "their access to it.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Activity updated",
                    content = @Content(schema = @Schema(implementation = ActivityResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = INVALID_BODY_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = NOT_ASSIGNED_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = ACTIVITY_NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public ActivityResponseDTO update(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId,
            @Parameter(description = ACTIVITY_ID_DESCRIPTION, example = ACTIVITY_ID_EXAMPLE)
            @PathVariable Long activityId,
            @Valid @RequestBody ActivityRequestDTO request) {
        return activityService.update(projectId, activityId, request);
    }

    @DeleteMapping(ACTIVITY_ID_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an activity",
            description = "Removes the activity from the project. The project itself is not affected.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Activity deleted", content = @Content),
            @ApiResponse(responseCode = "403", description = CANNOT_DELETE_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = ACTIVITY_NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public void delete(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId,
            @Parameter(description = ACTIVITY_ID_DESCRIPTION, example = ACTIVITY_ID_EXAMPLE)
            @PathVariable Long activityId) {
        activityService.delete(projectId, activityId);
    }
}
