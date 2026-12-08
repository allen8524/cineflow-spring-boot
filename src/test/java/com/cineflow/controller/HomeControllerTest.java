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

        when(publicMovieMetadataService.getKoreanProgram())
                .thenReturn(new PublicMovieMetadataService.KoreanProgram(List.of(heroMovie), List.of()));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attributeExists("heroMovies"))
                .andExpect(model().attributeExists("featuredMovie"))
                .andExpect(model().attributeDoesNotExist("boxOfficeMovies"))
                .andExpect(model().attribute("nowShowingMovies", List.of(heroMovie)))
                .andExpect(model().attributeExists("comingSoonMovies"));
    }

    @Test
    void homeRanksEligibleMoviesByDailyTrendAndLeavesUnrankedOnesInOriginalOrder() throws Exception {
        var one = PublicMovieMetadataDto.builder().localMovieId(10L).tmdbId(1L).build();
        var two = PublicMovieMetadataDto.builder().localMovieId(5L).tmdbId(2L).build();
        var unlinked = PublicMovieMetadataDto.builder().localMovieId(7L).build();
        var upcoming = PublicMovieMetadataDto.builder().tmdbId(3L).build();
        var upcomingUnranked = PublicMovieMetadataDto.builder().tmdbId(4L).build();

        when(publicMovieMetadataService.getKoreanProgram()).thenReturn(
                new PublicMovieMetadataService.KoreanProgram(List.of(one, unlinked, two), List.of(upcomingUnranked, upcoming)));
        when(publicMovieMetadataService.getDailyTrendRanks()).thenReturn(java.util.Map.of(99L, 0, 3L, 1, 2L, 2));
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("nowShowingMovies", List.of(two, one, unlinked)))
                .andExpect(model().attribute("comingSoonMovies", List.of(upcoming, upcomingUnranked)))
                .andExpect(model().attribute("allProgramMovies", List.of(upcoming, two, one, unlinked, upcomingUnranked)))
                .andExpect(model().attribute("heroMovies", List.of(one, unlinked, two)));
    }
}
