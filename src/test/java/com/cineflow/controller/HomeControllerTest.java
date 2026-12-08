package com.cineflow.controller;

import com.cineflow.domain.MovieStatus;
import com.cineflow.dto.PublicMovieMetadataDto;
import com.cineflow.service.PublicMovieMetadataService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class HomeControllerTest {

    @Mock
    private PublicMovieMetadataService publicMovieMetadataService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new HomeController(publicMovieMetadataService))
                .build();
    }

    @Test
    void countdownUsesTheActualReleaseDate() {
        var today = java.time.LocalDate.of(2026, 12, 8);
        var future = PublicMovieMetadataDto.builder().status(MovieStatus.COMING_SOON).releaseDate(today.plusDays(8)).build();
        var sameDay = PublicMovieMetadataDto.builder().status(MovieStatus.COMING_SOON).releaseDate(today).build();
        var past = PublicMovieMetadataDto.builder().status(MovieStatus.COMING_SOON).releaseDate(today.minusDays(1)).build();
        var undated = PublicMovieMetadataDto.builder().status(MovieStatus.COMING_SOON).build();
        org.junit.jupiter.api.Assertions.assertEquals("D-8", future.releaseCountdown(today));
        org.junit.jupiter.api.Assertions.assertEquals("D-DAY", sameDay.releaseCountdown(today));
        org.junit.jupiter.api.Assertions.assertNull(past.releaseCountdown(today));
        org.junit.jupiter.api.Assertions.assertNull(undated.releaseCountdown(today));
    }

    @Test
    void homeRendersSuccessfullyWithTmdbPublicLists() throws Exception {
        PublicMovieMetadataDto heroMovie = PublicMovieMetadataDto.builder()
                .tmdbId(550L)
                .title("TMDB Hero Movie")
                .status(MovieStatus.NOW_SHOWING)
                .bookingOpen(false)
                .active(false)
                .liveMetadata(true)
                .build();

        when(publicMovieMetadataService.getHeroMovies(3)).thenReturn(List.of(heroMovie));
        when(publicMovieMetadataService.getPopularMovies(8)).thenReturn(List.of(heroMovie));
        when(publicMovieMetadataService.getNowShowingMovies(12)).thenReturn(List.of(heroMovie));
        when(publicMovieMetadataService.getHomeComingSoonMovies(12)).thenReturn(List.of());

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attributeExists("heroMovies"))
                .andExpect(model().attributeExists("featuredMovie"))
                .andExpect(model().attributeExists("boxOfficeMovies"))
                .andExpect(model().attribute("nowShowingMovies", List.of(heroMovie)))
                .andExpect(model().attributeExists("comingSoonMovies"));
    }
}
