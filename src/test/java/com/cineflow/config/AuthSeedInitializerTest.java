package com.cineflow.config;

import com.cineflow.dto.SignupRequestDto;
import com.cineflow.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.web.ServerProperties;

import java.net.InetAddress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AuthSeedInitializerTest {

    private final AuthSeedInitializer initializer = new AuthSeedInitializer();
    private final UserService userService = mock(UserService.class);
    private final ServerProperties server = new ServerProperties();

    @Test
    void createsMemberThroughRegularRegistration() throws Exception {
        server.setAddress(InetAddress.getLoopbackAddress());

        initializer.initDemoUser(userService, server, "local-test-password").run();

        var registration = ArgumentCaptor.forClass(SignupRequestDto.class);
        verify(userService).register(registration.capture());
        assertThat(registration.getValue().getLoginId()).isEqualTo("demo-user");
        assertThat(registration.getValue().getPasswordConfirm()).isEqualTo("local-test-password");
    }

    @Test
    void requiresPasswordAndLoopbackBinding() throws Exception {
        initializer.initDemoUser(userService, server, "local-test-password").run();
        server.setAddress(InetAddress.getLoopbackAddress());
        initializer.initDemoUser(userService, server, "").run();
        initializer.initDemoUser(userService, server, "x".repeat(73)).run();

        verifyNoInteractions(userService);
    }

    @Test
    void leavesExistingAccountAlone() throws Exception {
        server.setAddress(InetAddress.getLoopbackAddress());
        when(userService.existsByLoginId("demo-user")).thenReturn(true);

        initializer.initDemoUser(userService, server, "local-test-password").run();

        verify(userService, never()).register(org.mockito.ArgumentMatchers.any());
    }
}
