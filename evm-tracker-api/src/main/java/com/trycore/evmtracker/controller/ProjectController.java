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

import com.trycore.evmtracker.dto.request.ProjectRequestDTO;
import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;
import com.trycore.evmtracker.dto.response.ProjectEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ProjectResponseDTO;
import com.trycore.evmtracker.service.ProjectService;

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
@RequestMapping(value = ProjectController.PROJECTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Projects", description = "Project management and consolidated Earned Value indicators")
public class ProjectController {

    static final String PROJECTS_PATH = "/api/v1/projects";

    private static final String PROJECT_ID_PATH = "/{projectId}";
    private static final String PROJECT_ID_DESCRIPTION = "Identifier of the project";
    private static final String PROJECT_ID_EXAMPLE = "1";
    private static final String NOT_FOUND_DESCRIPTION =
            "No project exists with that identifier, or the caller has no access to it at all. "
                    + "A 404 is used instead of a 403 so nobody can enumerate other people's projects";
    private static final String NOT_MANAGER_DESCRIPTION =
            "The caller only collaborates on this project and cannot modify or delete it";
    private static final String INVALID_BODY_DESCRIPTION =
            "The name is blank or a field exceeds its maximum length";

    private final ProjectService projectService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a project",
            description = "Registers a new project. Activities are added afterwards through the nested "
                    + "activities endpoint, so a newly created project starts with an empty activity list.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Project created; the Location header points to it",
                    content = @Content(schema = @Schema(implementation = ProjectResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = INVALID_BODY_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public ResponseEntity<ProjectResponseDTO> create(@Valid @RequestBody ProjectRequestDTO request) {
        ProjectResponseDTO createdProject = projectService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path(PROJECT_ID_PATH)
                .buildAndExpand(createdProject.getId())
                .toUri();
        return ResponseEntity.created(location).body(createdProject);
    }

    @GetMapping
    @Operation(summary = "List the projects visible to the caller, with their EVM indicators",
            description = "An ADMIN gets every project. A GESTOR gets the ones they own plus the ones "
                    + "where they hold at least one assigned activity; in the latter the response "
                    + "carries only their own activities and indicators computed over that subset. "
                    + "The accessLevel field says which case each project is.")
    @ApiResponse(responseCode = "200", description = "Projects returned, possibly an empty list",
            content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProjectEvmResponseDTO.class))))
    public List<ProjectEvmResponseDTO> findAll() {
        return projectService.findAll();
    }

    @GetMapping(PROJECT_ID_PATH)
    @Operation(summary = "Get one project with its EVM indicators",
            description = "Returns a single project, its activities and the consolidated indicators. "
                    + "An index reported as null means the underlying division was mathematically undefined.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Project found",
                    content = @Content(schema = @Schema(implementation = ProjectEvmResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "The identifier is not a number",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public ProjectEvmResponseDTO findById(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId) {
        return projectService.findById(projectId);
    }

    @PutMapping(value = PROJECT_ID_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Update a project",
            description = "Replaces the name and description of an existing project. "
                    + "Its activities are left untouched.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Project updated",
                    content = @Content(schema = @Schema(implementation = ProjectResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = INVALID_BODY_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = NOT_MANAGER_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public ProjectResponseDTO update(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId,
            @Valid @RequestBody ProjectRequestDTO request) {
        return projectService.update(projectId, request);
    }

    @DeleteMapping(PROJECT_ID_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a project",
            description = "Removes the project and, by cascade, every activity that belongs to it.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Project deleted", content = @Content),
            @ApiResponse(responseCode = "403", description = NOT_MANAGER_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = NOT_FOUND_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public void delete(
            @Parameter(description = PROJECT_ID_DESCRIPTION, example = PROJECT_ID_EXAMPLE)
            @PathVariable Long projectId) {
        projectService.delete(projectId);
    }
}
