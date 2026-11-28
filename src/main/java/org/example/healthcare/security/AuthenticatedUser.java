package org.example.healthcare.security;

import org.example.healthcare.entity.AppUser;
import org.example.healthcare.entity.AppUser.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public record AuthenticatedUser(
        Long userId,
        String fullName,
        String email,
        String passwordHash,
        Role role,
        boolean enabled,
        boolean accountNonLocked,
        int tokenVersion,
        Long doctorId,
        Long patientId,
        Long departmentId,
        Map<String, Object> attributes) implements UserDetails, OAuth2User {
    public AuthenticatedUser(Long userId, String fullName, String email, String passwordHash, Role role, boolean enabled,
                             Long doctorId, Long patientId, Long departmentId, Map<String, Object> attributes) {
        this(userId, fullName, email, passwordHash, role, enabled, true, 0, doctorId, patientId, departmentId, attributes);
    }

    public static AuthenticatedUser of(AppUser user, Long doctorId, Long patientId, LocalDateTime now) {
        Long departmentId = user.getDepartment() != null ? user.getDepartment().getDepartmentId() : null;
        return new AuthenticatedUser(user.getUserId(), user.getFullName(), user.getEmail(), user.getPasswordHash(),
                user.getRole(), user.isEnabled(), !user.isLockedAt(now), user.getTokenVersion(),
                doctorId, patientId, departmentId, Map.of());
    }

    public AuthenticatedUser withAttributes(Map<String, Object> oauthAttributes) {
        return new AuthenticatedUser(userId, fullName, email, passwordHash, role, enabled, accountNonLocked, tokenVersion,
                doctorId, patientId, departmentId, Map.copyOf(oauthAttributes));
    }

    public boolean hasRole(Role expected) {
        return role == expected;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
    }

    @Override
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    @Override
    public String getName() {
        return String.valueOf(userId);
    }

    @Override
    public String toString() {
        return "AuthenticatedUser[userId=" + userId + ", email=" + email + ", role=" + role + "]";
    }
}
