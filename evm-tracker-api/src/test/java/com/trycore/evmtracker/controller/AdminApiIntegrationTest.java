package com.trycore.evmtracker.controller;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trycore.evmtracker.config.DefaultUsersProperties;
import com.trycore.evmtracker.domain.RoleName;
import com.trycore.evmtracker.dto.request.AssignRoleRequestDTO;
import com.trycore.evmtracker.dto.request.CreateUserRequestDTO;
import com.trycore.evmtracker.dto.request.LoginRequestDTO;
import com.trycore.evmtracker.repository.UserRepository;

/** Covers the ADMIN surface: user administration, the user directory and the audit trail. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Admin API contract")
class AdminApiIntegrationTest {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String VALID_PASSWORD = "Str0ngPassw0rd";
    private static final long UNKNOWN_USER_ID = 999_999L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DefaultUsersProperties defaultUsersProperties;

    private String adminToken;

    @BeforeEach
    void authenticateAsAdmin() throws Exception {
        adminToken = tokenFor(defaultUsersProperties.getAdmin());
    }

    @Nested
    @DisplayName("User administration")
    class UserAdministration {

        @Test
        @DisplayName("creates a user and never echoes the password back")
        void createsUser() throws Exception {
            mockMvc.perform(authenticated(post(UserController.USERS_PATH))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createUserBody("nuevo.gestor", VALID_PASSWORD, "GESTOR")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.username").value("nuevo.gestor"))
                    .andExpect(jsonPath("$.role").value("GESTOR"))
                    .andExpect(jsonPath("$.enabled").value(true))
                    // Traceability: the account is attributed to whoever created it.
                    .andExpect(jsonPath("$.createdBy")
                            .value(defaultUsersProperties.getAdmin().getUsername()))
                    .andExpect(jsonPath("$.password").doesNotExist())
                    .andExpect(jsonPath("$.passwordHash").doesNotExist());
        }

        @Test
        @DisplayName("the stored password is a hash, never the plain text")
        void storesOnlyTheHash() throws Exception {
            mockMvc.perform(authenticated(post(UserController.USERS_PATH))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createUserBody("hash.check", VALID_PASSWORD, "GESTOR")))
                    .andExpect(status().isCreated());

            String storedHash = userRepository.findByUsernameIgnoreCase("hash.check")
                    .orElseThrow()
                    .getPasswordHash();

            assertNotEquals(VALID_PASSWORD, storedHash);
            assertTrue(storedHash.startsWith("$2"), "expected a BCrypt hash but found " + storedHash);
        }

        @Test
        @DisplayName("a duplicated username returns 409 instead of a database error")
        void rejectsDuplicateUsername() throws Exception {
            String body = createUserBody("duplicado", VALID_PASSWORD, "GESTOR");

            mockMvc.perform(authenticated(post(UserController.USERS_PATH))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isCreated());

            mockMvc.perform(authenticated(post(UserController.USERS_PATH))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").isNotEmpty());
        }

        @Test
        @DisplayName("a password shorter than the minimum returns 400 with the offending field")
        void rejectsShortPassword() throws Exception {
            mockMvc.perform(authenticated(post(UserController.USERS_PATH))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(createUserBody("corta.clave", "abc", "GESTOR")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.password").isNotEmpty());
        }

        @Test
        @DisplayName("assigns a new role to an existing user")
        void assignsRole() throws Exception {
            Long userId = createUser("cambia.rol", "GESTOR");
            String body = objectMapper.writeValueAsString(
                    AssignRoleRequestDTO.builder().role(RoleName.ADMIN).build());

            mockMvc.perform(authenticated(put(UserController.USERS_PATH + "/" + userId + "/role"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value("ADMIN"));
        }

        @Test
        @DisplayName("assigning a role to an unknown user returns 404")
        void rejectsRoleAssignmentToUnknownUser() throws Exception {
            String body = objectMapper.writeValueAsString(
                    AssignRoleRequestDTO.builder().role(RoleName.ADMIN).build());

            mockMvc.perform(authenticated(put(UserController.USERS_PATH + "/" + UNKNOWN_USER_ID + "/role"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("lists the bootstrap accounts created from the environment")
        void listsUsers() throws Exception {
            mockMvc.perform(authenticated(get(UserController.USERS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isNotEmpty())
                    .andExpect(jsonPath("$[*].username")
                            .value(Matchers.hasItem(defaultUsersProperties.getAdmin().getUsername())));
        }
    }

    @Nested
    @DisplayName("User directory")
    class UserDirectory {

        @Test
        @DisplayName("a GESTOR can read the directory, because assignment needs it")
        void gestorReadsDirectory() throws Exception {
            String gestorToken = tokenFor(defaultUsersProperties.getGestor());

            mockMvc.perform(get(AssignableUserController.USERS_PATH)
                            .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + gestorToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isNotEmpty())
                    .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        }
    }

    @Nested
    @DisplayName("Audit trail")
    class AuditTrail {

        @Test
        @DisplayName("records the login that produced the token")
        void recordsLogin() throws Exception {
            mockMvc.perform(authenticated(get(AuditLogController.AUDIT_LOGS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].action").value(Matchers.hasItem("LOGIN")))
                    .andExpect(jsonPath("$[*].username")
                            .value(Matchers.hasItem(defaultUsersProperties.getAdmin().getUsername())));
        }

        @Test
        @DisplayName("records the creation of a user with a readable detail")
        void recordsUserCreation() throws Exception {
            createUser("auditada", "GESTOR");

            mockMvc.perform(authenticated(get(AuditLogController.AUDIT_LOGS_PATH)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].entityType").value(Matchers.hasItem("User")))
                    .andExpect(jsonPath("$[*].detail")
                            .value(Matchers.hasItem(Matchers.containsString("auditada"))));
        }

        @Test
        @DisplayName("honours the requested page size")
        void honoursRequestedSize() throws Exception {
            // The @BeforeEach login guarantees at least one entry exists.
            mockMvc.perform(authenticated(get(AuditLogController.AUDIT_LOGS_PATH + "?size=1")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", Matchers.hasSize(1)));
        }

        @Test
        @DisplayName("clamps an out-of-range size instead of failing")
        void clampsOutOfRangeSize() throws Exception {
            mockMvc.perform(authenticated(get(AuditLogController.AUDIT_LOGS_PATH + "?size=99999")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").isArray());
        }

        @Test
        @DisplayName("a non-numeric size returns 400, not a server error")
        void rejectsNonNumericSize() throws Exception {
            mockMvc.perform(authenticated(get(AuditLogController.AUDIT_LOGS_PATH + "?size=many")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + adminToken);
    }

    private String createUserBody(String username, String password, String role) throws Exception {
        return objectMapper.writeValueAsString(CreateUserRequestDTO.builder()
                .username(username)
                .password(password)
                .fullName("Usuario de prueba")
                .role(RoleName.valueOf(role))
                .build());
    }

    private Long createUser(String username, String role) throws Exception {
        String responseBody = mockMvc.perform(authenticated(post(UserController.USERS_PATH))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createUserBody(username, VALID_PASSWORD, role)))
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
