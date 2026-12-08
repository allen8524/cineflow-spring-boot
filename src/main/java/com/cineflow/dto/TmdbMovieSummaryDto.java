package com.cineflow.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class TmdbMovieSummaryDto {

    private Long id;
    private String title;
    private String originalTitle;
    private String overview;
    private Double voteAverage;
    private Integer voteCount;
    private LocalDate releaseDate;
    private String posterPath;
    private String backdropPath;
    private List<Integer> genreIds = new ArrayList<>();
}
