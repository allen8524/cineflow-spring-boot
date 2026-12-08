package com.cineflow.config;

import com.cineflow.dto.SignupRequestDto;
import com.cineflow.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;

@Slf4j
@Configuration
@Profile("dev")
@RequiredArgsConstructor
public class AuthSeedInitializer {

    private static final String DEMO_USER_LOGIN = "demo-user";
    private static final String DEMO_USER_EMAIL = "demo-user@cineflow.example";

    @Value("${ADMIN_USERNAME:admin}")
    private String adminUsername;

    @Value("${ADMIN_PASSWORD:admin1234!}")
    private String adminPassword;

    @Value("${ADMIN_EMAIL:admin@cineflow.local}")
    private String adminEmail;

    @Value("${ADMIN_NAME:CineFlow 관리자}")
    private String adminName;

    @Value("${ADMIN_PHONE:010-0000-0000}")
    private String adminPhone;

    @Bean
    @ConditionalOnProperty(prefix = "app.auth", name = "demo-admin-enabled", havingValue = "true")
    CommandLineRunner initAuthSeed(UserService userService) {
        return args -> {
            if (userService.findByLoginId(adminUsername).isEmpty()) {
                userService.createAdminIfAbsent(adminUsername, adminEmail, adminPassword, adminName, adminPhone);
                log.info("Seed ADMIN account is ready. loginId={}", adminUsername);
            }
        };
    }

    @Bean
    CommandLineRunner initDemoUser(
            UserService userService,
            ServerProperties serverProperties,
            @Value("${app.auth.demo-user-password:}") String password
    ) {
        return args -> {
            if (!StringUtils.hasText(password)) {
                return;
            }
            var address = serverProperties.getAddress();
            if (address == null || !address.isLoopbackAddress()) {
                log.warn("Demo member account was not created. Bind the dev server to a loopback address.");
                return;
            }
            if (password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
                log.warn("Demo member account was not created. Set a password with at least 8 characters and at most 72 UTF-8 bytes.");
                return;
            }
            if (userService.existsByLoginId(DEMO_USER_LOGIN) || userService.existsByEmail(DEMO_USER_EMAIL)) {
                log.warn("Demo member account was not created. Its login ID or email is already in use.");
                return;
            }
            SignupRequestDto request = new SignupRequestDto();
            request.setLoginId(DEMO_USER_LOGIN);
            request.setEmail(DEMO_USER_EMAIL);
            request.setPassword(password);
            request.setPasswordConfirm(password);
            request.setName("CineFlow 테스트 회원");
            request.setPhone("010-0000-0001");
            userService.register(request);
            log.info("Demo member account created. loginId={}", DEMO_USER_LOGIN);
        };
    }
}
