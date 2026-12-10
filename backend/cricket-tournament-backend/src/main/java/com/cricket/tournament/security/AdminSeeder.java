package com.cricket.tournament.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;
import com.cricket.tournament.repository.AppUserRepository;

/** Creates the first admin from ADMIN_USERNAME / ADMIN_PASSWORD if no admin exists. */
@Component
public class AdminSeeder implements ApplicationRunner {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminSeeder(AppUserRepository users, PasswordEncoder encoder,
            @Value("${app.admin.username:}") String username,
            @Value("${app.admin.password:}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (username.isBlank() || password.isBlank()
                || users.existsByRole(UserRole.ADMIN)
                || users.existsByUsername(username)) {
            return;
        }
        users.save(new AppUser(username, encoder.encode(password),
                UserRole.ADMIN, UserStatus.ACTIVE));
    }
}
