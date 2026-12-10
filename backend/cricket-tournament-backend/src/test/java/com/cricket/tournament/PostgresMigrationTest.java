package com.cricket.tournament;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;
import com.cricket.tournament.repository.AppUserRepository;

/**
 * Runs the Flyway migrations and Hibernate schema validation against a real
 * PostgreSQL. Skipped unless POSTGRES_TEST_URL is set (CI provides it), e.g.
 *   POSTGRES_TEST_URL=jdbc:postgresql://localhost:5432/cricket_test
 *   POSTGRES_TEST_USER=postgres  POSTGRES_TEST_PASSWORD=...
 * The target database must be empty or already migrated by these scripts.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "POSTGRES_TEST_URL", matches = ".+")
class PostgresMigrationTest {

    @DynamicPropertySource
    static void postgres(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("POSTGRES_TEST_URL"));
        registry.add("spring.datasource.username",
                () -> System.getenv().getOrDefault("POSTGRES_TEST_USER", "postgres"));
        registry.add("spring.datasource.password",
                () -> System.getenv().getOrDefault("POSTGRES_TEST_PASSWORD", ""));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AppUserRepository users;

    @Test
    void migrationsApplyAndTheSchemaMatchesTheEntities() {
        // reaching this point means Flyway migrated and ddl-auto=validate accepted the schema
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success", Integer.class);
        assertTrue(applied != null && applied >= 1);

        Integer tables = jdbc.queryForObject(
                "select count(*) from information_schema.tables where table_schema = current_schema()"
                        + " and table_name in ('tournaments','teams','players','matches','innings',"
                        + "'ball_deliveries','match_players','app_users','audit_logs')",
                Integer.class);
        assertEquals(9, tables);
    }

    @Test
    void identityColumnsAndCheckConstraintsWork() {
        String name = "pg" + System.nanoTime();
        AppUser saved = users.save(new AppUser(name, "hash", UserRole.SCORER, UserStatus.PENDING));
        assertTrue(saved.getId() != null && saved.getId() > 0);
        assertEquals(UserStatus.PENDING, users.findByUsername(name).orElseThrow().getStatus());
        users.delete(saved);
    }
}
