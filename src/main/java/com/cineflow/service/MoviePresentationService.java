package com.cineflow.service;

import com.cineflow.dto.TmdbMoviePresentationDto;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class MoviePresentationService {
    private static final MoviePresentation EMPTY = new MoviePresentation(List.of(), List.of(), List.of(), List.of());
    private static final Pattern IMAGE_PATH = Pattern.compile("/[A-Za-z0-9_-]+\\.(?:jpe?g|png|webp)", Pattern.CASE_INSENSITIVE);
    private static final Pattern YOUTUBE_KEY = Pattern.compile("[A-Za-z0-9_-]{11}");
    private final TmdbClient client;
    private final Map<Long, Cached> cache = new HashMap<>();

    public MoviePresentationService(TmdbClient client) {
        this.client = client;
    }

    public MoviePresentation get(Long tmdbId) {
        if (tmdbId == null || tmdbId <= 0 || !client.isConfigured()) {
            return EMPTY;
        }

        synchronized (cache) {
            var saved = cache.get(tmdbId);
            if (saved != null && saved.expires().isAfter(Instant.now())) {
                return saved.presentation();
            }
        }
        MoviePresentation presentation;
        try {
            presentation = convert(client.getMoviePresentation(tmdbId));
        } catch (TmdbClientException ignored) {
            presentation = EMPTY;
        }
        synchronized (cache) {
            var now = Instant.now();
            cache.entrySet().removeIf(entry -> !entry.getValue().expires().isAfter(now));
            if (cache.size() >= 256) {
                cache.remove(cache.keySet().iterator().next());
            }
            cache.put(tmdbId, new Cached(now.plus(presentation.isEmpty() ? Duration.ofSeconds(30) : Duration.ofMinutes(10)), presentation));
        }
        return presentation;
    }

    private MoviePresentation convert(TmdbMoviePresentationDto data) {
        if (data == null) {
            return EMPTY;
        }
        List<Still> stills = data.images() == null ? List.of() : orEmpty(data.images().backdrops()).stream()
                .filter(Objects::nonNull).map(TmdbMoviePresentationDto.Backdrop::filePath).filter(MoviePresentationService::validImage)
                .distinct().limit(24).map(path -> new Still(client.buildStillThumbUrl(path), client.buildBackdropUrl(path))).toList();
        var videos = new LinkedHashMap<String, Trailer>();
        if (data.videos() != null) {
            orEmpty(data.videos().results()).stream().filter(Objects::nonNull)
                    .filter(v -> "YouTube".equalsIgnoreCase(v.site()) && v.key() != null && YOUTUBE_KEY.matcher(v.key()).matches())
                    .filter(v -> v.type() != null && List.of("Trailer", "Teaser", "Clip", "Featurette", "Behind the Scenes").contains(v.type()))
                    .sorted(Comparator.comparingInt((TmdbMoviePresentationDto.Video v) -> Boolean.TRUE.equals(v.official()) ? 0 : 1)
                            .thenComparingInt(v -> "Trailer".equals(v.type()) ? 0 : "Teaser".equals(v.type()) ? 1 : 2))
                    .forEach(v -> videos.putIfAbsent(v.key(), new Trailer(clean(v.name()).isEmpty() ? "영화 영상" : clean(v.name()),
                            "https://www.youtube.com/watch?v=" + v.key(),
                            "https://www.youtube-nocookie.com/embed/" + v.key(),
                            "https://i.ytimg.com/vi/" + v.key() + "/hqdefault.jpg")));
        }
        var directors = new LinkedHashMap<String, Person>();
        var cast = new LinkedHashMap<String, Person>();
        if (data.credits() != null) {
            for (var p : orEmpty(data.credits().crew())) {
                if (p != null && "Director".equalsIgnoreCase(p.job())) {
                    addPerson(directors, p, "");
                }
            }
            for (var p : orEmpty(data.credits().cast())) {
                if (p != null) {
                    addPerson(cast, p, clean(p.character()));
                }
            }
        }
        return new MoviePresentation(videos.values().stream().limit(12).toList(), stills,
                directors.values().stream().limit(8).toList(), cast.values().stream().limit(16).toList());
    }

    private void addPerson(Map<String, Person> people, TmdbMoviePresentationDto.Person person, String role) {
        String name = clean(person.name());
        if (!name.isEmpty()) {
            people.putIfAbsent(name, new Person(name, role,
                    validImage(person.profilePath()) ? client.buildPersonImageUrl(person.profilePath()) : null));
        }
    }

    private static boolean validImage(String path) {
        return path != null && IMAGE_PATH.matcher(path).matches();
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static <T> List<T> orEmpty(List<T> items) {
        return items == null ? List.of() : items;
    }

    private record Cached(Instant expires, MoviePresentation presentation) {}
    public record Still(String thumbUrl, String imageUrl) {}
    public record Trailer(String name, String watchUrl, String embedUrl, String thumbUrl) {}
    public record Person(String name, String role, String imageUrl) {}
    public record MoviePresentation(List<Trailer> trailers, List<Still> stills, List<Person> directors, List<Person> cast) {
        boolean isEmpty() {
            return trailers.isEmpty() && stills.isEmpty() && directors.isEmpty() && cast.isEmpty();
        }
    }
}
