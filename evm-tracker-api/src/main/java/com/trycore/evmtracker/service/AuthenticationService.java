package com.trycore.evmtracker.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.domain.AuditAction;
import com.trycore.evmtracker.dto.request.LoginRequestDTO;
import com.trycore.evmtracker.dto.response.AuthenticationResponseDTO;
import com.trycore.evmtracker.entity.User;
import com.trycore.evmtracker.security.JwtService;
import com.trycore.evmtracker.security.SecurityUser;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private static final String AUDITED_ENTITY_TYPE = "Authentication";
    private static final String LOGIN_DETAIL_TEMPLATE = "Successful login as %s";

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;

    /**
     * Bad credentials surface as AuthenticationException, which the security layer turns
     * into a 401 without disclosing whether it was the username or the password that failed.
     */
    @Transactional
    public AuthenticationResponseDTO login(LoginRequestDTO request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));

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
}
