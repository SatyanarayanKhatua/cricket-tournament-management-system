package com.cricket.tournament.security;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.cricket.tournament.repository.AppUserRepository;
import com.cricket.tournament.repository.AuditLogRepository;

import org.springframework.http.HttpMethod;

@Configuration
public class SecurityConfig {

    /** Match actions a scorer may perform (admins can do everything). */
    private static final String[] SCORER_MATCH_ACTIONS = {
            "/api/matches/*/draw", "/api/matches/*/cancel",
            "/api/matches/*/follow-on", "/api/matches/*/overs",
            "/api/matches/*/toss", "/api/matches/*/playing-xi",
            "/api/matches/*/substitutions", "/api/matches/*/revised-target",
            "/api/matches/*/next-day", "/api/matches/*/end-session",
            "/api/matches/*/player-of-the-match", "/api/matches/*/comments",
            "/api/matches/*/finalise"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
            JwtService jwtService, AppUserRepository users,
            AuditLogRepository auditLogs,
            @Qualifier("corsConfigurationSource") CorsConfigurationSource cors)
            throws Exception {

        JwtAuthFilter jwtAuthFilter = new JwtAuthFilter(jwtService, users);
        AuditFilter auditFilter = new AuditFilter(auditLogs);

        http
            .csrf(AbstractHttpConfigurer::disable)
            .cors(c -> c.configurationSource(cors))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) ->
                        writeError(res, 401, "Unauthorized", "Authentication is required"))
                .accessDeniedHandler((req, res, ex) ->
                        writeError(res, 403, "Forbidden", "You do not have permission to do this")))
            .authorizeHttpRequests(a -> a
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // API documentation
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                // logout / change-password need a logged-in user; other auth calls are public
                .requestMatchers("/api/auth/logout", "/api/auth/change-password").authenticated()
                .requestMatchers("/api/auth/**", "/api/health").permitAll()
                // user management and audit log: admin only, even for GET
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                // public read access (scoreboards, scorecards, live stream)
                .requestMatchers(HttpMethod.GET, "/api/**").permitAll()
                // live scoring: scorer or admin
                .requestMatchers("/api/innings/**").hasAnyRole("ADMIN", "SCORER")
                .requestMatchers("/api/matches/*/innings/**").hasAnyRole("ADMIN", "SCORER")
                .requestMatchers(SCORER_MATCH_ACTIONS).hasAnyRole("ADMIN", "SCORER")
                // everything else that changes data: admin only
                .anyRequest().hasRole("ADMIN"))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(auditFilter, JwtAuthFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:5173}") List<String> origins) {

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("X-Total-Count", "X-Page", "X-Page-Size"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private static void writeError(jakarta.servlet.http.HttpServletResponse res,
            int status, String error, String message) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write("{\"status\":" + status + ",\"error\":\"" + error
                + "\",\"message\":\"" + message + "\"}");
    }
}
