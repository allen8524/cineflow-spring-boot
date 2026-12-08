package com.cineflow.service;

import com.cineflow.config.TmdbProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;

class MoviePresentationServiceTest {
    private static final String JSON = """
            {"images":{"backdrops":[{"file_path":"/still.jpg"},{"file_path":"/still.jpg"},{"file_path":"//other.invalid/file.jpg"}]},
             "videos":{"results":[
             {"site":"YouTube","key":"ABCDEFGHIJK","type":"Teaser","name":"티저","official":true},
             {"site":"YouTube","key":"ZYXWVUTSRQP","type":"Trailer","name":"공식 예고편","official":true},
             {"site":"YouTube","key":"bad/key","type":"Trailer","name":"invalid","official":true}]},
             "credits":{"cast":[{"name":"배우 이름","character":"주연","profile_path":"/actor.png"}],
             "crew":[{"name":"감독 이름","job":"Director"},{"name":"편집","job":"Editor"}]}}
            """;

    @Test
    void mapsMediaAndCreditsOnceAndFiltersUntrustedPaths() {
        var properties = new TmdbProperties();
        properties.setBaseUrl("https://fixture.invalid/3");
        properties.setApiKey("fixture-key");
        properties.setImageBaseUrl("https://images.fixture.invalid/t/p");
        var builder = RestClient.builder().baseUrl(properties.resolveBaseUrl());
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(queryParam("append_to_response", "images,videos,credits"))
                .andRespond(withSuccess(JSON, MediaType.APPLICATION_JSON));
        var service = new MoviePresentationService(new TmdbClient(builder.build(), properties));
        var result = service.get(99L);
        assertThat(result.stills()).hasSize(1);
        assertThat(result.stills().get(0).imageUrl()).endsWith("/w1280/still.jpg");
        assertThat(result.trailers()).extracting(MoviePresentationService.Trailer::name).containsExactly("공식 예고편", "티저");
        assertThat(result.trailers().get(0).embedUrl()).isEqualTo("https://www.youtube-nocookie.com/embed/ZYXWVUTSRQP");
        assertThat(result.directors()).extracting(MoviePresentationService.Person::name).containsExactly("감독 이름");
        assertThat(result.cast().get(0).role()).isEqualTo("주연");
        assertThat(service.get(99L)).isSameAs(result);
        server.verify();
    }

    @Test
    void unavailableMediaDoesNotBreakMovieDetail() {
        var properties = new TmdbProperties();
        properties.setBaseUrl("https://fixture.invalid/3");
        properties.setApiKey("fixture-key");
        var builder = RestClient.builder().baseUrl(properties.resolveBaseUrl());
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(queryParam("append_to_response", "images,videos,credits")).andRespond(withServerError());
        var service = new MoviePresentationService(new TmdbClient(builder.build(), properties));
        assertThat(service.get(99L).isEmpty()).isTrue();
        assertThat(service.get(null).isEmpty()).isTrue();
        server.verify();
    }
}
