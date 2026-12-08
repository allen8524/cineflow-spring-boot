package com.cineflow.controller;

import com.cineflow.domain.Movie;
import com.cineflow.dto.PublicMovieMetadataDto;
import com.cineflow.service.MovieService;
import com.cineflow.service.MoviePresentationService;
import com.cineflow.service.PublicMovieMetadataService;
import com.cineflow.service.ScheduleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;


@Controller
@RequiredArgsConstructor
@RequestMapping
public class MovieController {

    private final MovieService movieService;
    private final PublicMovieMetadataService publicMovieMetadataService;
    private final ScheduleService scheduleService;
    private final MoviePresentationService moviePresentationService;

    @GetMapping({"/movies", "/movielist.html"})
    public String redirectFilmList() {
        return "redirect:/#now-playing";
    }

    @GetMapping("/movies/{id}")
    public String detail(@PathVariable Long id, Model model) {
        return renderDetail(publicMovieMetadataService.getProgramMovieDetail(id), model);
    }

    @GetMapping("/moviesingle.html")
    public String detailByParam(@RequestParam(name = "id", required = false) Long id) {
        if (id == null) {
            return "redirect:/#now-playing";
        }
        return "redirect:/movies/" + id;
    }

    private String renderDetail(PublicMovieMetadataDto movie, Model model) {
        Movie linkedLocalMovie = resolveLinkedLocalMovie(movie);
        Long linkedMovieId = linkedLocalMovie != null ? linkedLocalMovie.getId() : null;
        boolean hasShowtime = movie.isBookable() && linkedMovieId != null
                && !scheduleService.getSchedulesForMovie(linkedMovieId).isEmpty();

        model.addAttribute("movie", movie);
        model.addAttribute("presentation", moviePresentationService.get(movie.getTmdbId()));
        model.addAttribute("relatedMovies", publicMovieMetadataService.getRelatedMovies(movie.getTmdbId(), 4));
        model.addAttribute("hasShowtime", hasShowtime);
        return "movies/detail";
    }

    private Movie resolveLinkedLocalMovie(PublicMovieMetadataDto movie) {
        if (movie == null || movie.getLocalMovieId() == null) {
            return null;
        }

        return movieService.findActiveMovie(movie.getLocalMovieId()).orElse(null);
    }
}
