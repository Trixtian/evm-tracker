package com.trycore.evmtracker.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.trycore.evmtracker.domain.ProjectAccessLevel;
import com.trycore.evmtracker.domain.RoleName;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.entity.Role;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.repository.ActivityRepository;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;
import com.trycore.evmtracker.security.SecurityUser;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProjectAccessPolicy")
class ProjectAccessPolicyTest {

    private static final Long ADMIN_ID = 1L;
    private static final Long OWNER_ID = 2L;
    private static final Long OUTSIDER_ID = 3L;
    private static final Long PROJECT_ID = 10L;

    @Mock
    private ActivityRepository activityRepository;

    private ProjectAccessPolicy projectAccessPolicy;
    private User owner;
    private User outsider;

    @BeforeEach
    void setUp() {
        projectAccessPolicy = new ProjectAccessPolicy(new AuthenticatedUserProvider(), activityRepository);
        owner = userWith(OWNER_ID, "owner", RoleName.GESTOR);
        outsider = userWith(OUTSIDER_ID, "outsider", RoleName.GESTOR);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("an ADMIN is an administrator of every project")
    void adminReachesForeignProject() {
        authenticateAs(userWith(ADMIN_ID, "admin", RoleName.ADMIN));

        assertEquals(Optional.of(ProjectAccessLevel.ADMINISTRATOR),
                projectAccessPolicy.resolveAccessLevel(projectOwnedBy(owner)));
    }

    @Test
    @DisplayName("an ADMIN is resolved without paying for the membership query")
    void adminSkipsTheMembershipQuery() {
        authenticateAs(userWith(ADMIN_ID, "admin", RoleName.ADMIN));

        projectAccessPolicy.resolveAccessLevel(projectOwnedBy(owner));

        verify(activityRepository, never()).existsByProjectIdAndAssignedToId(anyLong(), anyLong());
    }

    @Test
    @DisplayName("the owner of a project is resolved as OWNER without querying activities")
    void ownerReachesOwnProject() {
        authenticateAs(owner);

        assertEquals(Optional.of(ProjectAccessLevel.OWNER),
                projectAccessPolicy.resolveAccessLevel(projectOwnedBy(owner)));
        verify(activityRepository, never()).existsByProjectIdAndAssignedToId(anyLong(), anyLong());
    }

    @Test
    @DisplayName("a GESTOR holding an assigned activity collaborates on a project they do not own")
    void assignedUserBecomesCollaborator() {
        authenticateAs(outsider);
        when(activityRepository.existsByProjectIdAndAssignedToId(PROJECT_ID, OUTSIDER_ID)).thenReturn(true);

        assertEquals(Optional.of(ProjectAccessLevel.COLLABORATOR),
                projectAccessPolicy.resolveAccessLevel(projectOwnedBy(owner)));
    }

    @Test
    @DisplayName("a GESTOR with no assigned activity has no access at all")
    void unassignedUserHasNoAccess() {
        authenticateAs(outsider);
        when(activityRepository.existsByProjectIdAndAssignedToId(PROJECT_ID, OUTSIDER_ID)).thenReturn(false);

        assertTrue(projectAccessPolicy.resolveAccessLevel(projectOwnedBy(owner)).isEmpty());
    }

    @Test
    @DisplayName("a project without an owner is not reachable by a plain GESTOR")
    void ownerlessProjectIsNotReachable() {
        authenticateAs(outsider);
        lenient().when(activityRepository.existsByProjectIdAndAssignedToId(PROJECT_ID, OUTSIDER_ID))
                .thenReturn(false);

        assertTrue(projectAccessPolicy.resolveAccessLevel(projectOwnedBy(null)).isEmpty());
    }

    @Test
    @DisplayName("an empty security context is a programming error, not silent access")
    void refusesToDecideWithoutAnAuthenticatedUser() {
        SecurityContextHolder.clearContext();

        assertThrows(IllegalStateException.class,
                () -> projectAccessPolicy.resolveAccessLevel(projectOwnedBy(owner)));
    }

    @Test
    @DisplayName("OWNER and ADMINISTRATOR manage the project; COLLABORATOR only reads it")
    void describesWhatEachLevelAllows() {
        assertTrue(ProjectAccessLevel.ADMINISTRATOR.allowsProjectManagement());
        assertTrue(ProjectAccessLevel.OWNER.allowsEveryActivity());
        assertTrue(!ProjectAccessLevel.COLLABORATOR.allowsProjectManagement());
        assertTrue(!ProjectAccessLevel.COLLABORATOR.allowsEveryActivity());
    }

    private void authenticateAs(User user) {
        SecurityUser principal = new SecurityUser(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private User userWith(Long id, String username, RoleName roleName) {
        return User.builder()
                .id(id)
                .username(username)
                .passwordHash("irrelevant-for-this-test")
                .role(Role.builder().id(id).name(roleName).build())
                .enabled(true)
                .build();
    }

    private Project projectOwnedBy(User projectOwner) {
        return Project.builder().id(PROJECT_ID).name("Any project").owner(projectOwner).build();
    }
}
