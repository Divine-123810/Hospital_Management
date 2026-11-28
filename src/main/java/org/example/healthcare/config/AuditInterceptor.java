package org.example.healthcare.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.example.healthcare.entity.AuditLog.AuditAction;
import org.example.healthcare.entity.AuditLog;
import org.example.healthcare.security.AccessGuard;
import org.example.healthcare.security.AuthenticatedUser;
import org.example.healthcare.service.AuditService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class AuditInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    private static final Set<String> SENSITIVE_READS = Set.of("patients", "consultations", "observations");

    private final AuditService auditService;
    private final AccessGuard access;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!(handler instanceof HandlerMethod)) {
            return;
        }
        String path = request.getRequestURI();
        if (path.startsWith("/api/auth/")) {
            return;
        }
        String method = request.getMethod();
        int status = response.getStatus();
        String resourceType = resourceType(path);
        boolean write = !"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method);
        boolean denied = status == HttpStatus.FORBIDDEN.value();
        if (!write && !denied && !SENSITIVE_READS.contains(resourceType)) {
            return;
        }
        Optional<AuthenticatedUser> user = access.current();
        Map<String, String> pathVariables = pathVariables(request);

        AuditLog entry = new AuditLog();
        entry.setAction(denied ? AuditAction.ACCESS_DENIED : actionFor(method));
        entry.setHttpMethod(method);
        entry.setPath(path.length() > 255 ? path.substring(0, 255) : path);
        entry.setStatusCode(status);
        entry.setResourceType(resourceType);
        entry.setResourceId(firstNumber(pathVariables, "id", "patientId"));
        entry.setPatientId(patientId(resourceType, path, pathVariables, user));
        entry.setIpAddress(request.getRemoteAddr());
        user.ifPresent(u -> {
            entry.setUserId(u.userId());
            entry.setUserEmail(u.email());
            entry.setUserRole(u.role());
        });
        if (ex != null) {
            entry.setDetails(ex.getClass().getSimpleName());
        }
        auditService.record(entry);
    }

    private static AuditAction actionFor(String method) {
        return switch (method) {
            case "GET" -> AuditAction.VIEW;
            case "POST" -> AuditAction.CREATE;
            case "DELETE" -> AuditAction.DELETE;
            default -> AuditAction.UPDATE;
        };
    }

    private static String resourceType(String path) {
        String[] parts = path.split("/");
        return parts.length > 2 ? parts[2] : "";
    }

    private static Long patientId(String resourceType, String path, Map<String, String> vars, Optional<AuthenticatedUser> user) {
        Long fromPath = firstNumber(vars, "patientId");
        if (fromPath != null) {
            return fromPath;
        }
        if ("patients".equals(resourceType)) {
            if (path.startsWith("/api/patients/me")) {
                return user.map(AuthenticatedUser::patientId).orElse(null);
            }
            return firstNumber(vars, "id");
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> pathVariables(HttpServletRequest request) {
        Object vars = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        return vars instanceof Map<?, ?> map ? (Map<String, String>) map : Map.of();
    }

    private static Long firstNumber(Map<String, String> vars, String... names) {
        for (String name : names) {
            String value = vars.get(name);
            if (value != null && value.matches("\\d{1,18}")) {
                return Long.valueOf(value);
            }
        }
        return null;
    }
}
