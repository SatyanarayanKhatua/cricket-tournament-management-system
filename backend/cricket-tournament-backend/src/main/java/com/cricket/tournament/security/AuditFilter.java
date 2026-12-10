package com.cricket.tournament.security;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.cricket.tournament.entity.AuditLog;
import com.cricket.tournament.repository.AuditLogRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Records who changed what. Never logs request bodies (no passwords). */
public class AuditFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(AuditFilter.class);

    private final AuditLogRepository repository;

    public AuditFilter(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String m = request.getMethod();
        return !(m.equals("POST") || m.equals("PUT")
                || m.equals("PATCH") || m.equals("DELETE"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        try {
            chain.doFilter(request, response);
        } finally {
            try {
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                String user = auth != null && auth.isAuthenticated()
                        && !"anonymousUser".equals(auth.getPrincipal())
                        ? String.valueOf(auth.getPrincipal()) : null;
                repository.save(new AuditLog(user, request.getMethod(),
                        request.getRequestURI(), response.getStatus()));
            } catch (RuntimeException e) {
                log.warn("Could not write audit log", e);
            }
        }
    }
}
