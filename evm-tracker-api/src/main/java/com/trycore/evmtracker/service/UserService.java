package com.trycore.evmtracker.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.AuditAction;
import com.trycore.evmtracker.domain.RoleName;
import com.trycore.evmtracker.dto.request.AssignRoleRequestDTO;
import com.trycore.evmtracker.dto.request.CreateUserRequestDTO;
import com.trycore.evmtracker.dto.request.UpdateUserRequestDTO;
import com.trycore.evmtracker.dto.response.UserResponseDTO;
import com.trycore.evmtracker.entity.Role;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.exception.DuplicateResourceException;
import com.trycore.evmtracker.exception.ForbiddenOperationException;
import com.trycore.evmtracker.repository.RoleRepository;
import com.trycore.evmtracker.repository.UserRepository;
import com.trycore.evmtracker.security.AuthenticatedUserProvider;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private static final String AUDITED_ENTITY_TYPE = "User";
    private static final String USER_NOT_FOUND_TEMPLATE = "User %d was not found";
    private static final String ROLE_NOT_FOUND_TEMPLATE = "Role %s is not configured";
    private static final String DUPLICATE_USERNAME_TEMPLATE = "Username '%s' is already taken";
    private static final String SELF_DEMOTION_MESSAGE =
            "No puedes quitarte a ti mismo el rol de administrador";

    // Audit detail is user-facing text, like the EVM status labels, so it is written in Spanish.
    private static final String CREATED_DETAIL_TEMPLATE = "Creó el usuario '%s' con rol %s";
    private static final String ROLE_CHANGED_DETAIL_TEMPLATE = "Cambió el rol de '%s' de %s a %s";
    private static final String UPDATED_DETAIL_TEMPLATE = "Actualizó el usuario '%s' (%s)";
    private static final String PASSWORD_CHANGE_NOTE = "contraseña restablecida";
    private static final String PROFILE_CHANGE_NOTE = "datos de perfil";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final AuditLogService auditLogService;

    public List<UserResponseDTO> findAll() {
        return userRepository.findAllByOrderByUsernameAsc().stream().map(this::toResponse).toList();
    }

    @Transactional
    public UserResponseDTO create(CreateUserRequestDTO request) {
        String username = request.getUsername().trim();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException(DUPLICATE_USERNAME_TEMPLATE.formatted(username));
        }

        User user = userRepository.save(User.builder()
                .username(username)
                // The raw password never reaches the database, only its BCrypt hash.
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .role(requireRole(request.getRole()))
                .enabled(true)
                .build());

        auditLogService.record(AuditAction.CREATE, AUDITED_ENTITY_TYPE, user.getId(),
                CREATED_DETAIL_TEMPLATE.formatted(user.getUsername(), request.getRole()));
        return toResponse(user);
    }

    @Transactional
    public UserResponseDTO assignRole(Long userId, AssignRoleRequestDTO request) {
        User user = requireUser(userId);
        RoleName previousRole = user.getRoleName();
        applyRole(user, request.getRole());

        auditLogService.record(AuditAction.UPDATE, AUDITED_ENTITY_TYPE, user.getId(),
                ROLE_CHANGED_DETAIL_TEMPLATE.formatted(user.getUsername(), previousRole, request.getRole()));
        return toResponse(user);
    }

    /**
     * Edits the name, the role and optionally the password. The username is never touched:
     * it is the key every audit entry refers to.
     */
    @Transactional
    public UserResponseDTO update(Long userId, UpdateUserRequestDTO request) {
        User user = requireUser(userId);

        user.setFullName(request.getFullName());
        applyRole(user, request.getRole());

        boolean passwordChanged = request.getPassword() != null && !request.getPassword().isBlank();
        if (passwordChanged) {
            user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        }

        auditLogService.record(AuditAction.UPDATE, AUDITED_ENTITY_TYPE, user.getId(),
                UPDATED_DETAIL_TEMPLATE.formatted(user.getUsername(),
                        passwordChanged ? PASSWORD_CHANGE_NOTE : PROFILE_CHANGE_NOTE));
        return toResponse(user);
    }

    /**
     * Guards the one change nobody can undo from the interface: the last administrator
     * demoting themselves would leave the installation with no way back into /admin.
     */
    private void applyRole(User user, RoleName requestedRole) {
        boolean isSelf = authenticatedUserProvider.findCurrentUser()
                .map(currentUser -> currentUser.getId().equals(user.getId()))
                .orElse(false);

        if (isSelf && user.getRoleName() == RoleName.ADMIN && requestedRole != RoleName.ADMIN) {
            throw new ForbiddenOperationException(SELF_DEMOTION_MESSAGE);
        }
        user.setRole(requireRole(requestedRole));
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(USER_NOT_FOUND_TEMPLATE.formatted(userId)));
    }

    private Role requireRole(RoleName roleName) {
        return roleRepository.findByName(roleName)
                .orElseThrow(() -> new EntityNotFoundException(ROLE_NOT_FOUND_TEMPLATE.formatted(roleName)));
    }

    private UserResponseDTO toResponse(User user) {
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
