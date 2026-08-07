package com.trycore.evmtracker.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.RoleName;
import com.trycore.evmtracker.entity.Role;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.repository.RoleRepository;
import com.trycore.evmtracker.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Creates the two roles and the two bootstrap accounts from the injected environment.
 * Idempotent: an existing username is left untouched, so a password rotated from the
 * admin UI is never overwritten by a restart.
 */
@Slf4j
@Component
@Order(DefaultUserInitializer.INITIALIZER_ORDER)
@EnableConfigurationProperties(DefaultUsersProperties.class)
@RequiredArgsConstructor
public class DefaultUserInitializer implements ApplicationRunner {

    /** Runs before the demo data, which needs the ADMIN account to exist as its owner. */
    static final int INITIALIZER_ORDER = 10;

    private static final String ADMIN_ROLE_DESCRIPTION = "Full access to every project, user and audit log";
    private static final String GESTOR_ROLE_DESCRIPTION = "Access limited to the projects they own";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final DefaultUsersProperties defaultUsersProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Role adminRole = ensureRole(RoleName.ADMIN, ADMIN_ROLE_DESCRIPTION);
        Role gestorRole = ensureRole(RoleName.GESTOR, GESTOR_ROLE_DESCRIPTION);

        ensureUser(defaultUsersProperties.getAdmin(), adminRole);
        ensureUser(defaultUsersProperties.getGestor(), gestorRole);
    }

    private Role ensureRole(RoleName roleName, String description) {
        return roleRepository.findByName(roleName)
                .orElseGet(() -> roleRepository.save(
                        Role.builder().name(roleName).description(description).build()));
    }

    private void ensureUser(DefaultUsersProperties.Credentials credentials, Role role) {
        if (userRepository.existsByUsernameIgnoreCase(credentials.getUsername())) {
            return;
        }
        userRepository.save(User.builder()
                .username(credentials.getUsername())
                .passwordHash(passwordEncoder.encode(credentials.getPassword()))
                .fullName(credentials.getFullName())
                .role(role)
                .enabled(true)
                .build());
        // The password itself is never logged, only the fact that the account was created.
        log.info("Created default {} account '{}'", role.getName(), credentials.getUsername());
    }
}
