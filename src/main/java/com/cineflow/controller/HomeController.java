package com.cineflow.controller;

import com.cineflow.dto.PublicMovieMetadataDto;
import com.cineflow.service.PublicMovieMetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private static final int HOME_PROGRAM_LIMIT = 12;

    private final PublicMovieMetadataService publicMovieMetadataService;

    @GetMapping({"/", "/index.html"})
    public String home(Model model) {
        var program = publicMovieMetadataService.getKoreanProgram();
        var ranks = program.nowShowing().isEmpty() && program.comingSoon().isEmpty()
                ? Map.<Long, Integer>of() : publicMovieMetadataService.getDailyTrendRanks();
        Comparator<PublicMovieMetadataDto> trendOrder = Comparator.comparingInt(movie ->
                movie.getTmdbId() == null ? Integer.MAX_VALUE : ranks.getOrDefault(movie.getTmdbId(), Integer.MAX_VALUE));
        List<PublicMovieMetadataDto> heroMovies = program.movies().stream().limit(3).toList();
        List<PublicMovieMetadataDto> nowShowingMovies = program.nowShowing().stream().sorted(trendOrder).limit(HOME_PROGRAM_LIMIT).toList();
        List<PublicMovieMetadataDto> comingSoonMovies = program.comingSoon().stream().sorted(trendOrder).limit(HOME_PROGRAM_LIMIT).toList();

        model.addAttribute("programToday", publicMovieMetadataService.programDate());
        model.addAttribute("heroMovies", heroMovies);
        model.addAttribute("featuredMovie", heroMovies.stream().findFirst().orElse(null));
        model.addAttribute("allProgramMovies", java.util.stream.Stream.concat(nowShowingMovies.stream(), comingSoonMovies.stream())
                .sorted(trendOrder).toList());
        model.addAttribute("nowShowingMovies", nowShowingMovies);
        model.addAttribute("comingSoonMovies", comingSoonMovies);
        return "index";
    }
}
