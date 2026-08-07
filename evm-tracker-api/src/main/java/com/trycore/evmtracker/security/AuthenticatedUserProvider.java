package com.trycore.evmtracker.security;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import com.trycore.evmtracker.domain.RoleName;
import com.trycore.evmtracker.entity.User;

/** Single place that reads the current principal, so no service touches SecurityContextHolder. */
@Component
public class AuthenticatedUserProvider {

    private static final String NO_AUTHENTICATED_USER_MESSAGE = "No authenticated user in the security context";
    private static final String SYSTEM_USERNAME = "system";

    public Optional<User> findCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        return authentication.getPrincipal() instanceof SecurityUser securityUser
                ? Optional.of(securityUser.getUser())
                : Optional.empty();
    }

    public User requireCurrentUser() {
        return findCurrentUser()
                .orElseThrow(() -> new IllegalStateException(NO_AUTHENTICATED_USER_MESSAGE));
    }

    public boolean isCurrentUserAdmin() {
        return findCurrentUser().map(user -> user.getRoleName() == RoleName.ADMIN).orElse(false);
    }

    /** Used by auditing when work runs outside a request, such as the startup initializers. */
    public String currentUsernameOrSystem() {
        return findCurrentUser().map(User::getUsername).orElse(SYSTEM_USERNAME);
    }
}
