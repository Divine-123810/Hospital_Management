package org.example.healthcare.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.healthcare.repository.RevokedAccessTokenRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String TOKEN_ERROR_ATTRIBUTE = "hospital.tokenError";
    public static final String TOKEN_CLAIMS_ATTRIBUTE = "hospital.tokenClaims";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AppUserDetailsService userDetailsService;
    private final RevokedAccessTokenRepository revokedTokens;

    public JwtAuthenticationFilter(JwtService jwtService, AppUserDetailsService userDetailsService,
                                   RevokedAccessTokenRepository revokedTokens) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
        this.revokedTokens = revokedTokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            authenticate(header.substring(BEARER_PREFIX.length()).trim(), request);
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token, HttpServletRequest request) {
        try {
            JwtService.TokenClaims claims = jwtService.parse(token);
            if (claims.jti() != null && revokedTokens.existsById(claims.jti())) {
                refuse(request, "This token was logged out, please log in again");
                return;
            }
            AuthenticatedUser user = userDetailsService.loadUserByUsername(claims.email());
            if (!user.isEnabled()) {
                refuse(request, "This account is deactivated");
            } else if (!user.isAccountNonLocked()) {
                refuse(request, "This account is temporarily locked after too many failed logins");
            } else if (user.tokenVersion() != claims.tokenVersion()) {
                refuse(request, "This token is no longer valid (password changed or logged out everywhere)");
            } else {
                var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
                request.setAttribute(TOKEN_CLAIMS_ATTRIBUTE, claims);
            }
        } catch (ExpiredJwtException e) {
            refuse(request, "The token has expired, please log in again or use your refresh token");
        } catch (JwtException | IllegalArgumentException e) {
            refuse(request, "The token is not valid");
        } catch (UsernameNotFoundException e) {
            refuse(request, "The account of this token no longer exists");
        }
    }

    private static void refuse(HttpServletRequest request, String reason) {
        request.setAttribute(TOKEN_ERROR_ATTRIBUTE, reason);
    }
}
