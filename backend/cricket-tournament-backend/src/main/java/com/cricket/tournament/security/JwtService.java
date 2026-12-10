package com.cricket.tournament.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.cricket.tournament.entity.AppUser;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@Service
public class JwtService {

    public static final String ACCESS = "access";
    public static final String REFRESH = "refresh";

    private final SecretKey key;
    private final long accessMillis;
    private final long refreshMillis;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-minutes:30}") long accessMinutes,
            @Value("${app.jwt.refresh-days:7}") long refreshDays) {

        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret (JWT_SECRET) must be at least 32 characters");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.accessMillis = accessMinutes * 60_000L;
        this.refreshMillis = refreshDays * 24L * 3_600_000L;
    }

    public long accessSeconds() {
        return accessMillis / 1000;
    }

    public String generateAccessToken(AppUser user) {
        return build(user, ACCESS, accessMillis);
    }

    public String generateRefreshToken(AppUser user) {
        return build(user, REFRESH, refreshMillis);
    }

    private String build(AppUser user, String type, long millis) {
        Date now = new Date();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("typ", type)
                .claim("ver", user.getTokenVersion())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + millis))
                .signWith(key)
                .compact();
    }

    /** Returns the claims, or null if the token is invalid or expired. */
    public Claims parse(String token) {
        try {
            return Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }
}
