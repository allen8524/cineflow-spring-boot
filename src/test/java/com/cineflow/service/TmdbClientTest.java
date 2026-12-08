package com.cineflow.service;

import com.cineflow.config.TmdbProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TmdbClientTest {
    private final TmdbProperties properties = new TmdbProperties();
    private MockRestServiceServer server;
    private TmdbClient client;

    @BeforeEach
    void setUp() {
        properties.setBaseUrl("https://tmdb.example.invalid/3");
        var builder = RestClient.builder().baseUrl(properties.resolveBaseUrl());
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TmdbClient(builder.build(), properties);
    }

    @Test
    void v3KeyAuthorizesSearchListAndDetail() {
        properties.setApiKey("  fixture-key  ");
        server.expect(requestTo("https://tmdb.example.invalid/3/search/movie?api_key=fixture-key&language=ko-KR&query=Test"))
                .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://tmdb.example.invalid/3/movie/now_playing?api_key=fixture-key&language=ko-KR&page=1&region=KR"))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://tmdb.example.invalid/3/movie/123?api_key=fixture-key&language=ko-KR&append_to_response=images,videos,release_dates"))
                .andRespond(withSuccess("{\"id\":123}", MediaType.APPLICATION_JSON));
        assertThat(client.isConfigured()).isTrue();
        client.searchMovies("Test");
        client.getNowPlayingMovies();
        assertThat(client.getMovieDetailWithMedia(123L).getId()).isEqualTo(123L);
        server.verify();
    }

    @Test
    void existingBearerTokenTakesPrecedenceWithoutSendingTheKey() {
        properties.setBearerToken("fixture-token");
        properties.setApiKey("fixture-key");
        server.expect(requestTo("https://tmdb.example.invalid/3/movie/popular?language=ko-KR&page=1"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer fixture-token"))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));
        client.getPopularMovies();
        server.verify();
    }

    @Test
    void missingCredentialsFailBeforeSendingARequest() {
        properties.setApiKey(" ");
        assertThat(client.isConfigured()).isFalse();
        assertThatThrownBy(client::getUpcomingMovies).isInstanceOfSatisfying(
                TmdbClientException.class, e -> assertThat(e.isConfigurationError()).isTrue());
        server.verify();
    }

    @Test
    void authenticationFailureDoesNotExposeTheKeyOrUpstreamBody() {
        properties.setApiKey("fixture-key");
        server.expect(queryParam("api_key", "fixture-key"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("fixture-key"));
        assertThatThrownBy(client::getUpcomingMovies)
                .isInstanceOf(TmdbClientException.class)
                .hasMessageContaining("TMDB 인증")
                .hasMessageNotContaining("fixture-key");
        server.verify();
    }

    @Test
    void networkFailureDoesNotRetainAnExceptionContainingCredentials() {
        properties.setApiKey("fixture-key");
        server.expect(queryParam("api_key", "fixture-key"))
                .andRespond(request -> { throw new IOException("secret fixture-key"); });
        assertThatThrownBy(client::getUpcomingMovies).isInstanceOfSatisfying(TmdbClientException.class,
                e -> {
                    assertThat(e.isNetworkError()).isTrue();
                    assertThat(e.getCause()).isNull();
                    assertThat(e.getMessage()).doesNotContain("fixture-key");
                });
        server.verify();
    }

    @Test
    void dailyTrendingRequestsTheDayWindowAndKeepsReturnedOrder() {
        properties.setBearerToken("fixture-token");
        server.expect(requestTo("https://tmdb.example.invalid/3/trending/movie/day?language=ko-KR"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer fixture-token"))
                .andRespond(withSuccess("""
                        {"results":[{"id":3},{"id":1}]}
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.getDailyTrendingMovies().getResults())
                .extracting(com.cineflow.dto.TmdbMovieSummaryDto::getId)
                .containsExactly(3L, 1L);
        server.verify();
    }
}
