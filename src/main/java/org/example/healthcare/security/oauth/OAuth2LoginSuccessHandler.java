package org.example.healthcare.security.oauth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.example.healthcare.dto.response.AuthResponse;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.security.AuthenticatedUser;
import org.example.healthcare.security.SecurityErrorResponses.JsonResponseWriter;
import org.example.healthcare.service.AuditService;
import org.example.healthcare.service.AuthService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final AuditService auditService;
    private final String redirectUri;

    public OAuth2LoginSuccessHandler(AuthService authService, AuditService auditService,
                                     @Value("${app.oauth2.redirect-uri:}") String redirectUri) {
        this.authService = authService;
        this.auditService = auditService;
        this.redirectUri = redirectUri;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
        AuthResponse tokens = authService.withTokens(user);
        auditService.event(AuditAction.LOGIN_SUCCESS, user.userId(), user.email(), user.role(), "Google login");

        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        if (redirectUri != null && !redirectUri.isBlank()) {
            String target = UriComponentsBuilder.fromUriString(redirectUri)
                    .fragment("access_token=" + URLEncoder.encode(tokens.getAccessToken(), StandardCharsets.UTF_8)
                            + "&token_type=Bearer&expires_in=" + tokens.getExpiresIn()
                            + "&refresh_token=" + URLEncoder.encode(tokens.getRefreshToken(), StandardCharsets.UTF_8))
                    .build().toUriString();
            response.sendRedirect(target);
            return;
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accessToken", tokens.getAccessToken());
        body.put("tokenType", "Bearer");
        body.put("expiresIn", tokens.getExpiresIn());
        body.put("refreshToken", tokens.getRefreshToken());
        body.put("refreshExpiresIn", tokens.getRefreshExpiresIn());
        body.put("userId", user.userId());
        body.put("fullName", user.fullName());
        body.put("email", user.email());
        body.put("role", user.role().name());
        body.put("patientId", user.patientId());
        body.put("doctorId", user.doctorId());
        JsonResponseWriter.write(response, HttpServletResponse.SC_OK, body);
    }
}
