package com.cricket.tournament.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;

import io.jsonwebtoken.Claims;

class SecurityUnitTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234";

    private static AppUser user() {
        return new AppUser("alice", "hash", UserRole.SCORER, UserStatus.ACTIVE);
    }

    @Test
    void aShortSecretIsRejectedAtStartup() {
        assertThrows(IllegalStateException.class, () -> new JwtService("too-short", 30, 7));
    }

    @Test
    void tokensCarryTheirTypeAndTheUsersTokenVersion() {
        JwtService jwt = new JwtService(SECRET, 30, 7);
        AppUser u = user();
        u.setTokenVersion(3);

        Claims access = jwt.parse(jwt.generateAccessToken(u));
        assertEquals("alice", access.getSubject());
        assertEquals(JwtService.ACCESS, access.get("typ", String.class));
        assertEquals(3, access.get("ver", Integer.class));

        assertEquals(JwtService.REFRESH, jwt.parse(jwt.generateRefreshToken(u)).get("typ", String.class));
        assertEquals(30 * 60, jwt.accessSeconds());
    }

    @Test
    void tamperedExpiredOrForeignTokensAreRejected() {
        JwtService jwt = new JwtService(SECRET, 30, 7);
        String token = jwt.generateAccessToken(user());

        assertNull(jwt.parse(token + "x"));
        assertNull(jwt.parse("not-a-token"));
        assertNull(jwt.parse(null));
        assertNull(new JwtService("another-secret-another-secret-12345", 30, 7).parse(token));
        assertNull(new JwtService(SECRET, -1, 7).parse(new JwtService(SECRET, -1, 7).generateAccessToken(user())));
        assertNotNull(jwt.parse(token));
    }

    @Test
    void fiveFailuresLockAUserFromOneAddressUntilTheyLogInSuccessfully() {
        LoginAttemptService attempts = new LoginAttemptService();

        for (int i = 0; i < LoginAttemptService.MAX_FAILURES - 1; i++) {
            attempts.recordFailure("Bob", "1.2.3.4");
            assertFalse(attempts.isLocked("bob", "1.2.3.4"));
        }
        attempts.recordFailure("bob", "1.2.3.4");
        assertTrue(attempts.isLocked("BOB", "1.2.3.4"));

        // another address or another user is not affected
        assertFalse(attempts.isLocked("bob", "9.9.9.9"));
        assertFalse(attempts.isLocked("carol", "1.2.3.4"));

        attempts.recordSuccess("bob", "1.2.3.4");
        assertFalse(attempts.isLocked("bob", "1.2.3.4"));
    }
}
