package com.cineflow.controller;

import com.cineflow.service.TheaterService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class SupportController {

    private final TheaterService theaterService;

    @GetMapping("/support")
    public String support(Model model) {
        model.addAttribute("supportTheaters", theaterService.getAllTheaters());
        return "support/index";
    }

    @GetMapping("/support.html")
    public String legacySupport() {
        return "redirect:/support";
    }
}
