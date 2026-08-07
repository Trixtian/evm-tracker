package com.trycore.evmtracker.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.trycore.evmtracker.common.SecurityConstants;
import com.trycore.evmtracker.dto.request.AssignRoleRequestDTO;
import com.trycore.evmtracker.dto.request.CreateUserRequestDTO;
import com.trycore.evmtracker.dto.request.UpdateUserRequestDTO;
import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;
import com.trycore.evmtracker.dto.response.UserResponseDTO;
import com.trycore.evmtracker.service.UserService;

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

/** Every route sits under /api/v1/admin, which the security configuration restricts to ADMIN. */
@RestController
@RequestMapping(value = UserController.USERS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@PreAuthorize(SecurityConstants.HAS_ROLE_ADMIN)
@Tag(name = "User administration", description = "User creation and role assignment. ADMIN only")
public class UserController {

    static final String USERS_PATH = "/api/v1/admin/users";

    private static final String USER_ID_PATH = "/{userId}";
    private static final String USER_ROLE_PATH = "/{userId}/role";
    private static final String USER_ID_DESCRIPTION = "Identifier of the user";
    private static final String USER_ID_EXAMPLE = "2";
    private static final String FORBIDDEN_DESCRIPTION = "The caller is not an ADMIN";

    private final UserService userService;

    @GetMapping
    @Operation(summary = "List every user",
            description = "Returns all accounts with their role. Password hashes are never included.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Users returned",
                    content = @Content(array = @ArraySchema(
                            schema = @Schema(implementation = UserResponseDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Missing or invalid token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = FORBIDDEN_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public List<UserResponseDTO> findAll() {
        return userService.findAll();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a user",
            description = "Registers an account with the given role. The password is stored only "
                    + "as a BCrypt hash and is never returned.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "User created",
                    content = @Content(schema = @Schema(implementation = UserResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "A field is missing or the password is too short",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = FORBIDDEN_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "409", description = "The username is already taken",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public UserResponseDTO create(@Valid @RequestBody CreateUserRequestDTO request) {
        return userService.create(request);
    }

    @PutMapping(value = USER_ID_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Edit a user",
            description = "Changes the full name, the role and optionally the password. "
                    + "The username cannot be changed: it is the key every audit entry refers to. "
                    + "Leaving the password empty keeps the current one.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User updated",
                    content = @Content(schema = @Schema(implementation = UserResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "The role is missing or the password is too short",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403",
                    description = "The caller is not an ADMIN, or is trying to remove their own "
                            + "administrator role",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "No user exists with that identifier",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public UserResponseDTO update(
            @Parameter(description = USER_ID_DESCRIPTION, example = USER_ID_EXAMPLE)
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserRequestDTO request) {
        return userService.update(userId, request);
    }

    @PutMapping(value = USER_ROLE_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Assign a role to a user",
            description = "Replaces the role of an existing account. The change takes effect on the "
                    + "user's next request, because authorities are reloaded from the database each time.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Role assigned",
                    content = @Content(schema = @Schema(implementation = UserResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "The role is missing or unknown",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = FORBIDDEN_DESCRIPTION,
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "No user exists with that identifier",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public UserResponseDTO assignRole(
            @Parameter(description = USER_ID_DESCRIPTION, example = USER_ID_EXAMPLE)
            @PathVariable Long userId,
            @Valid @RequestBody AssignRoleRequestDTO request) {
        return userService.assignRole(userId, request);
    }
}
