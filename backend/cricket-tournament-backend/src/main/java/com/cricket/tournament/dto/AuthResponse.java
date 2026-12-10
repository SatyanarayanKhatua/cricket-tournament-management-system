package com.cricket.tournament.dto;

public class AuthResponse {

    private final String token;          // access token (kept for convenience)
    private final String accessToken;
    private final String refreshToken;
    private final long expiresInSeconds;
    private final String username;
    private final String role;

    public AuthResponse(String accessToken, String refreshToken,
            long expiresInSeconds, String username, String role) {
        this.token = accessToken;
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresInSeconds = expiresInSeconds;
        this.username = username;
        this.role = role;
    }

    public String getToken() { return token; }
    public String getAccessToken() { return accessToken; }
    public String getRefreshToken() { return refreshToken; }
    public long getExpiresInSeconds() { return expiresInSeconds; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
}
