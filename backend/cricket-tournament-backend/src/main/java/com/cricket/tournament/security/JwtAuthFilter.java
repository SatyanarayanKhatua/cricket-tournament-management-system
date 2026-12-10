package com.cricket.tournament.security;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserStatus;
import com.cricket.tournament.repository.AppUserRepository;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authenticates a Bearer access token. The user is re-read from the database
 * on every request so role changes, disabling and logout take effect at once.
 * (Not a Spring bean: it is added to the security filter chain only.)
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AppUserRepository users;

    public JwtAuthFilter(JwtService jwtService, AppUserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            Claims claims = jwtService.parse(header.substring(7));

            if (claims != null
                    && JwtService.ACCESS.equals(claims.get("typ", String.class))) {

                AppUser user = users.findByUsername(claims.getSubject()).orElse(null);
                Integer version = claims.get("ver", Integer.class);

                if (user != null
                        && user.getStatus() == UserStatus.ACTIVE
                        && version != null
                        && version == user.getTokenVersion()) {

                    SecurityContextHolder.getContext().setAuthentication(
                            new UsernamePasswordAuthenticationToken(
                                    user.getUsername(), null,
                                    List.of(new SimpleGrantedAuthority(
                                            "ROLE_" + user.getRole().name()))));
                }
            }
        }

        chain.doFilter(request, response);
    }
}
