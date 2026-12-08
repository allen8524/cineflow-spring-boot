package com.cineflow.controller;

import com.cineflow.domain.Theater;
import com.cineflow.dto.SignupRequestDto;
import com.cineflow.service.TheaterService;
import com.cineflow.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.hamcrest.Matchers.instanceOf;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class AuthSupportControllerPageTest {

    @Mock
    private UserService userService;

    @Mock
    private TheaterService theaterService;

    private MockMvc supportMockMvc;
    private MockMvc authMockMvc;

    @BeforeEach
    void setUp() {
        supportMockMvc = MockMvcBuilders.standaloneSetup(new SupportController(theaterService)).build();
        authMockMvc = MockMvcBuilders.standaloneSetup(new AuthController(userService))
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    @Test
    void supportRendersSuccessfully() throws Exception {
        var theaters = List.of(Theater.builder().name("가산디지털").region("서울").build());
        when(theaterService.getAllTheaters()).thenReturn(theaters);
        supportMockMvc.perform(get("/support"))
                .andExpect(status().isOk())
                .andExpect(view().name("support/index"))
                .andExpect(model().attribute("supportTheaters", theaters));
    }

    @Test
    void supportNoticeRendersItsOwnPageAndNeighbors() throws Exception {
        supportMockMvc.perform(get("/support/notices/2"))
                .andExpect(status().isOk())
                .andExpect(view().name("support/notice"))
                .andExpect(model().attributeExists("notice", "newerNotice", "olderNotice"));
    }

    @Test
    void unknownNoticeReturnsNotFound() throws Exception {
        supportMockMvc.perform(get("/support/notices/999"))
                .andExpect(status().isNotFound());
    }


    @Test
    void legacySupportRedirectsToCanonicalRoute() throws Exception {
        supportMockMvc.perform(get("/support.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/support"));
    }

    @Test
    void loginRendersSuccessfully() throws Exception {
        authMockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/login"));
    }

    @Test
    void signupRendersSuccessfullyWithFormObject() throws Exception {
        authMockMvc.perform(get("/signup"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/signup"))
                .andExpect(model().attribute("signupRequest", instanceOf(SignupRequestDto.class)));
    }

    @Test
    void myPageRedirectsAnAnonymousVisitorToLogin() throws Exception {
        authMockMvc.perform(get("/mypage/profile"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void myPageRendersOnlyTheSignedInMembersProfile() throws Exception {
        var account = com.cineflow.domain.User.builder().loginId("fixture")
                .name("테스트 회원").email("fixture@example.test").phone("01000000000").build();
        var auth = new org.springframework.security.authentication.TestingAuthenticationToken(
                new com.cineflow.security.AuthenticatedUser(account), null, "ROLE_USER");
        org.springframework.security.core.context.SecurityContextHolder.getContext().setAuthentication(auth);
        try {
            authMockMvc.perform(get("/mypage/profile").param("loginId", "other"))
                    .andExpect(status().isOk())
                    .andExpect(view().name("auth/mypage"))
                    .andExpect(model().attribute("accountLoginId", "fixture"))
                    .andExpect(model().attributeDoesNotExist("user", "password"));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
    }
}
