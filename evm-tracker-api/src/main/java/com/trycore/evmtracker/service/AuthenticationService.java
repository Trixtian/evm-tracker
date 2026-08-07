package com.trycore.evmtracker.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.AuditAction;
import com.trycore.evmtracker.dto.request.LoginRequestDTO;
import com.trycore.evmtracker.dto.response.AuthenticationResponseDTO;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.exception.InvalidCredentialsException;
import com.trycore.evmtracker.security.JwtService;
import com.trycore.evmtracker.security.SecurityUser;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private static final String AUDITED_ENTITY_TYPE = "Authentication";
    private static final String LOGIN_DETAIL_TEMPLATE = "Inició sesión como %s";

    /*
     * One message for every failure mode. BadCredentialsException, UsernameNotFoundException,
     * DisabledException and LockedException must be indistinguishable from outside: telling
     * them apart would let anyone probe which usernames exist and which accounts are disabled.
     */
    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid username or password";

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    @Transactional
    public AuthenticationResponseDTO login(LoginRequestDTO request) {
        Authentication authentication = authenticate(request);
        User user = ((SecurityUser) authentication.getPrincipal()).getUser();

        // Set before auditing so the entry is attributed to the user who just logged in.
        SecurityContextHolder.getContext().setAuthentication(authentication);
        auditLogService.record(AuditAction.LOGIN, AUDITED_ENTITY_TYPE, user.getId(),
                LOGIN_DETAIL_TEMPLATE.formatted(user.getRoleName()));

        return AuthenticationResponseDTO.builder()
                .token(jwtService.issueToken(user.getUsername(), user.getRoleName().name()))
                .expiresInSeconds(jwtService.expiration().toSeconds())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .role(user.getRoleName())
                .build();
    }

    /**
     * Translates every authentication failure into one exception with one message.
     * The real reason is logged for whoever operates the system, never returned to the caller.
     */
    private Authentication authenticate(LoginRequestDTO request) {
        try {
            return authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
        } catch (AuthenticationException exception) {
            log.warn("Failed login attempt for '{}': {}",
                    request.getUsername(), exception.getClass().getSimpleName());
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }
    }
}
