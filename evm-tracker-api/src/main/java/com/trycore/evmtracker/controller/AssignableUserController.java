package com.trycore.evmtracker.controller;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;
import com.trycore.evmtracker.dto.response.UserResponseDTO;
import com.trycore.evmtracker.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/**
 * Read-only user directory for the activity assignment picker. Kept outside /admin because a
 * GESTOR needs it to assign work, and it exposes no credential material.
 */
@RestController
@RequestMapping(value = AssignableUserController.USERS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "User directory", description = "Users that can be assigned to an activity")
public class AssignableUserController {

    static final String USERS_PATH = "/api/v1/users";

    private final UserService userService;

    @GetMapping
    @Operation(summary = "List users available for assignment",
            description = "Identity only: id, username, full name and role. Being assigned to an "
                    + "activity does not grant access to its project.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Users returned",
                    content = @Content(array = @ArraySchema(
                            schema = @Schema(implementation = UserResponseDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public List<UserResponseDTO> findAssignable() {
        return userService.findAll();
    }
}
