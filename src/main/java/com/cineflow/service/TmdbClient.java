package com.cineflow.service;

import com.cineflow.config.TmdbProperties;
import com.cineflow.dto.TmdbMovieDetailDto;
import com.cineflow.dto.TmdbMoviePresentationDto;
import com.cineflow.dto.TmdbMovieSearchResponseDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

@Slf4j
@Service
@RequiredArgsConstructor
public class TmdbClient {

    private static final String DEFAULT_POSTER_SIZE = "w500";
    private static final String DEFAULT_BACKDROP_SIZE = "w1280";
    private static final String TMDB_SETUP_GUIDE = "TMDB 영화 검색을 사용하려면 TMDB_API_KEY 또는 TMDB_BEARER_TOKEN을 설정하세요.";
    private static final String TMDB_NETWORK_ERROR = "TMDB request failed because the TMDB server could not be reached. Please try again later.";
    private static final String TMDB_SEARCH_FAILURE = "TMDB movie search request failed. Please try again later.";
    private static final String TMDB_DETAIL_FAILURE = "TMDB movie detail request failed. Please try again later.";
    private static final String TMDB_LIST_FAILURE = "TMDB movie list request failed. Please try again later.";
    private static final String DETAIL_APPEND_TO_RESPONSE = "release_dates";
    private static final int DEFAULT_LIST_PAGE = 1;

    private final RestClient tmdbRestClient;
    private final TmdbProperties tmdbProperties;

    public boolean isConfigured() {
        return StringUtils.hasText(tmdbProperties.resolveBaseUrl())
                && (tmdbProperties.resolveBearerToken() != null || tmdbProperties.resolveApiKey() != null);
    }

    public TmdbMovieSearchResponseDto searchMovies(String query) {
        if (!StringUtils.hasText(query)) {
            return new TmdbMovieSearchResponseDto();
        }

        ensureApiConfigured();

        try {
            TmdbMovieSearchResponseDto response = tmdbRestClient.get()
                    .uri(uriBuilder -> buildSearchUri(uriBuilder, query.trim()))
                    .headers(this::applyAuthorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, clientResponse) -> {
                        throw upstreamFailure(TMDB_SEARCH_FAILURE, clientResponse.getStatusCode());
                    })
                    .body(TmdbMovieSearchResponseDto.class);

            return response != null ? response : new TmdbMovieSearchResponseDto();
        } catch (TmdbClientException exception) {
            throw exception;
        } catch (RestClientException exception) {
            log.warn("TMDB movie search request failed. Exception type: {}", exception.getClass().getSimpleName());
            throw TmdbClientException.network(TMDB_NETWORK_ERROR, null);
        }
    }

    public TmdbMovieDetailDto getMovieDetail(Long movieId) {
        return getMovieDetail(movieId, false);
    }

    public TmdbMovieSearchResponseDto getNowPlayingMovies() {
        return getMovieCollection(uri -> buildListUri(uri, "/movie/now_playing", "KR"));
    }

    public TmdbMovieSearchResponseDto getPopularMovies() {
        return getMovieCollection("/movie/popular");
    }

    public TmdbMovieSearchResponseDto getDailyTrendingMovies() {
        return getMovieCollection(uri -> withApiKey(uri)
                .path("/trending/movie/day")
                .queryParam("language", tmdbProperties.resolveLanguage())
                .build());
    }

    public TmdbMovieSearchResponseDto getUpcomingMovies() {
        return getMovieCollection("/movie/upcoming");
    }

    public TmdbMovieSearchResponseDto getKoreanTheatricalReleases(java.time.LocalDate from) {
        return getMovieCollection(uri -> withApiKey(uri)
                .path("/discover/movie")
                .queryParam("language", tmdbProperties.resolveLanguage())
                .queryParam("region", "KR")
                .queryParam("with_release_type", "3|2")
                .queryParam("release_date.gte", from)
                .queryParam("release_date.lte", from.plusDays(90))
                .queryParam("include_adult", false)
                .queryParam("sort_by", "popularity.desc")
                .queryParam("page", DEFAULT_LIST_PAGE)
                .build());
    }

    public TmdbMovieDetailDto getMovieDetailWithReleaseDates(Long movieId) {
        return getMovieDetail(movieId, true);
    }

    private TmdbMovieDetailDto getMovieDetail(Long movieId, boolean includeRelatedMedia) {
        if (movieId == null || movieId <= 0) {
            throw new IllegalArgumentException("TMDB movie id is invalid. id=" + movieId);
        }

        ensureApiConfigured();

        try {
            TmdbMovieDetailDto response = tmdbRestClient.get()
                    .uri(uriBuilder -> buildDetailUri(uriBuilder, movieId, includeRelatedMedia))
                    .headers(this::applyAuthorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, clientResponse) -> {
                        throw upstreamFailure(TMDB_DETAIL_FAILURE, clientResponse.getStatusCode());
                    })
                    .body(TmdbMovieDetailDto.class);

            if (response == null) {
                throw TmdbClientException.upstream(TMDB_DETAIL_FAILURE + " Empty response received.");
            }
            return response;
        } catch (TmdbClientException exception) {
            throw exception;
        } catch (RestClientException exception) {
            log.warn("TMDB movie detail request failed. Exception type: {}", exception.getClass().getSimpleName());
            throw TmdbClientException.network(TMDB_NETWORK_ERROR, null);
        }
    }

    public TmdbMoviePresentationDto getMoviePresentation(Long movieId) {
        ensureApiConfigured();
        try {
            return tmdbRestClient.get()
                    .uri(uri -> withApiKey(uri).path("/movie/{movieId}")
                            .queryParam("language", tmdbProperties.resolveLanguage())
                            .queryParam("include_image_language", "ko,null,en")
                            .queryParam("include_video_language", "ko,en")
                            .queryParam("append_to_response", "images,videos,credits")
                            .build(movieId))
                    .headers(this::applyAuthorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) ->
                            { throw upstreamFailure(TMDB_DETAIL_FAILURE, response.getStatusCode()); })
                    .body(TmdbMoviePresentationDto.class);
        } catch (RestClientException exception) {
            throw TmdbClientException.network(TMDB_NETWORK_ERROR, null);
        }
    }

    public String buildStillThumbUrl(String path) {
        return buildImageUrl(path, "w300");
    }

    public String buildPersonImageUrl(String path) {
        return buildImageUrl(path, "w185");
    }

    public String buildPosterUrl(String posterPath) {
        return buildImageUrl(posterPath, DEFAULT_POSTER_SIZE);
    }

    public String buildBackdropUrl(String backdropPath) {
        return buildImageUrl(backdropPath, DEFAULT_BACKDROP_SIZE);
    }

    private java.net.URI buildSearchUri(UriBuilder uriBuilder, String query) {
        return withApiKey(uriBuilder)
                .path("/search/movie")
                .queryParam("language", tmdbProperties.resolveLanguage())
                .queryParam("query", query)
                .build();
    }

    private TmdbMovieSearchResponseDto getMovieCollection(String path) {
        return getMovieCollection(uri -> buildListUri(uri, path));
    }

    private TmdbMovieSearchResponseDto getMovieCollection(java.util.function.Function<UriBuilder, java.net.URI> uriFactory) {
        ensureApiConfigured();

        try {
            TmdbMovieSearchResponseDto response = tmdbRestClient.get()
                    .uri(uriFactory)
                    .headers(this::applyAuthorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, clientResponse) -> {
                        throw upstreamFailure(TMDB_LIST_FAILURE, clientResponse.getStatusCode());
                    })
                    .body(TmdbMovieSearchResponseDto.class);

            return response != null ? response : new TmdbMovieSearchResponseDto();
        } catch (TmdbClientException exception) {
            throw exception;
        } catch (RestClientException exception) {
            log.warn("TMDB movie list request failed. Exception type: {}", exception.getClass().getSimpleName());
            throw TmdbClientException.network(TMDB_NETWORK_ERROR, null);
        }
    }

    private java.net.URI buildListUri(UriBuilder uriBuilder, String path) {
        return buildListUri(uriBuilder, path, null);
    }

    private java.net.URI buildListUri(UriBuilder uriBuilder, String path, String region) {
        UriBuilder uri = withApiKey(uriBuilder).path(path)
                .queryParam("language", tmdbProperties.resolveLanguage())
                .queryParam("page", DEFAULT_LIST_PAGE);
        if (region != null) {
            uri.queryParam("region", region);
        }
        return uri.build();
    }

    private java.net.URI buildDetailUri(UriBuilder uriBuilder, Long movieId, boolean includeRelatedMedia) {
        UriBuilder configuredUriBuilder = withApiKey(uriBuilder)
                .path("/movie/{movieId}")
                .queryParam("language", tmdbProperties.resolveLanguage());

        if (includeRelatedMedia) {
            configuredUriBuilder = configuredUriBuilder.queryParam("append_to_response", DETAIL_APPEND_TO_RESPONSE);
        }

        return configuredUriBuilder.build(movieId);
    }

    private UriBuilder withApiKey(UriBuilder uriBuilder) {
        return tmdbProperties.resolveBearerToken() == null
                ? uriBuilder.queryParam("api_key", tmdbProperties.resolveApiKey())
                : uriBuilder;
    }

    private void applyAuthorization(HttpHeaders headers) {
        String bearerToken = tmdbProperties.resolveBearerToken();
        if (bearerToken != null) {
            headers.setBearerAuth(bearerToken);
        }
    }

    private void ensureApiConfigured() {
        if (!isConfigured()) {
            throw TmdbClientException.configuration(TMDB_SETUP_GUIDE);
        }
    }

    private TmdbClientException upstreamFailure(String message, HttpStatusCode status) {
        if (status.value() == 401 || status.value() == 403) {
            return TmdbClientException.upstream("TMDB 인증이 거부됐어요. 설정한 API 키 또는 읽기 토큰을 확인해 주세요.");
        }
        return TmdbClientException.upstream(message + " status=" + status.value());
    }

    private String buildImageUrl(String imagePath, String size) {
        if (!StringUtils.hasText(imagePath)) {
            return null;
        }
        if (imagePath.startsWith("http://") || imagePath.startsWith("https://")) {
            return imagePath;
        }

        String imageBaseUrl = tmdbProperties.resolveImageBaseUrl();
        if (!StringUtils.hasText(imageBaseUrl)) {
            return null;
        }

        String normalizedBaseUrl = StringUtils.trimTrailingCharacter(imageBaseUrl.trim(), '/');
        String normalizedPath = imagePath.startsWith("/") ? imagePath : "/" + imagePath;
        return normalizedBaseUrl + "/" + size + normalizedPath;
    }
}
