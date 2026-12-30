package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import ro.trailbuddy.config.AppProperties;
import ro.trailbuddy.entity.Role;
import ro.trailbuddy.entity.User;
import ro.trailbuddy.repository.UserRepository;

import java.util.Locale;

/** Creates the first administrator from ADMIN_* settings when the database has none (i.e. no demo seed). */
@Component
@RequiredArgsConstructor
@Slf4j
class AdminBootstrap implements ApplicationRunner {
    private final AppProperties properties;
    private final UserRepository users;
    private final PasswordEncoder passwords;

    @Override
    public void run(ApplicationArguments args) {
        AppProperties.Admin admin = properties.admin();
        if (admin == null || !StringUtils.hasText(admin.username()) || !StringUtils.hasText(admin.email())
                || !StringUtils.hasText(admin.password()) || users.existsByRole(Role.ADMINISTRATOR)) {
            return;
        }
        User user = new User();
        user.setUsername(admin.username().toLowerCase(Locale.ROOT));
        user.setEmail(admin.email().toLowerCase(Locale.ROOT));
        user.setDisplayName(admin.username());
        user.setPasswordHash(passwords.encode(admin.password()));
        user.setRole(Role.ADMINISTRATOR);
        users.save(user);
        log.info("Created initial administrator account");
    }
}
