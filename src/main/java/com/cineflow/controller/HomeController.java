package com.cineflow.controller;

import com.cineflow.dto.PublicMovieMetadataDto;
import com.cineflow.service.PublicMovieMetadataService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@Controller
@RequiredArgsConstructor
public class HomeController {

    private static final int HOME_PROGRAM_LIMIT = 12;

    private final PublicMovieMetadataService publicMovieMetadataService;

    @GetMapping({"/", "/index.html"})
    public String home(Model model) {
        var program = publicMovieMetadataService.getKoreanProgram();
        List<PublicMovieMetadataDto> heroMovies = program.movies().stream().limit(3).toList();
        List<PublicMovieMetadataDto> nowShowingMovies = program.nowShowing().stream().limit(HOME_PROGRAM_LIMIT).toList();
        List<PublicMovieMetadataDto> comingSoonMovies = program.comingSoon().stream().limit(HOME_PROGRAM_LIMIT).toList();

        model.addAttribute("programToday", publicMovieMetadataService.programDate());
        model.addAttribute("heroMovies", heroMovies);
        model.addAttribute("featuredMovie", heroMovies.stream().findFirst().orElse(null));
        model.addAttribute("nowShowingMovies", nowShowingMovies);
        model.addAttribute("comingSoonMovies", comingSoonMovies);
        return "index";
    }
}
