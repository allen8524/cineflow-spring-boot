package com.cineflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TmdbMoviePresentationDto(Images images, Videos videos, Credits credits) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Images(List<Backdrop> backdrops) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Backdrop(@JsonProperty("file_path") String filePath) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Videos(List<Video> results) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Video(String key, String site, String type, String name, Boolean official) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Credits(List<Person> cast, List<Person> crew) {}
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Person(String name, String character, String job, @JsonProperty("profile_path") String profilePath) {}
}
