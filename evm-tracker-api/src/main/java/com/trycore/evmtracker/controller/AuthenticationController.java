package com.trycore.evmtracker.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.trycore.evmtracker.dto.request.LoginRequestDTO;
import com.trycore.evmtracker.dto.response.ApiErrorResponseDTO;
import com.trycore.evmtracker.dto.response.AuthenticationResponseDTO;
import com.trycore.evmtracker.dto.response.UserResponseDTO;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;
import com.trycore.evmtracker.service.AuthenticationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(value = AuthenticationController.AUTH_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Token issuing and current identity")
public class AuthenticationController {

    static final String AUTH_PATH = "/api/v1/auth";

    private static final String LOGIN_PATH = "/login";
    private static final String CURRENT_USER_PATH = "/me";

    private final AuthenticationService authenticationService;
    private final AuthenticatedUserProvider authenticatedUserProvider;

    @PostMapping(value = LOGIN_PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Exchange credentials for a JWT",
            description = "The only public endpoint of the API. Send the returned token on every "
                    + "subsequent request as the header: Authorization: Bearer <token>.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token issued",
                    content = @Content(schema = @Schema(implementation = AuthenticationResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Username or password is blank",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class))),
            @ApiResponse(responseCode = "401",
                    description = "Credentials are invalid or the account is disabled. The message does "
                            + "not reveal which of the two failed",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public AuthenticationResponseDTO login(@Valid @RequestBody LoginRequestDTO request) {
        return authenticationService.login(request);
    }

    @GetMapping(CURRENT_USER_PATH)
    @Operation(summary = "Describe the authenticated user",
            description = "Lets the frontend restore the session identity from a stored token "
                    + "without decoding the JWT itself.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Current identity",
                    content = @Content(schema = @Schema(implementation = UserResponseDTO.class))),
            @ApiResponse(responseCode = "401", description = "Missing, expired or invalid token",
                    content = @Content(schema = @Schema(implementation = ApiErrorResponseDTO.class)))
    })
    public UserResponseDTO currentUser() {
        var user = authenticatedUserProvider.requireCurrentUser();
        return UserResponseDTO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .role(user.getRoleName())
                .enabled(user.isEnabled())
                .createdBy(user.getCreatedBy())
                .createdDate(user.getCreatedDate())
                .build();
    }
}
