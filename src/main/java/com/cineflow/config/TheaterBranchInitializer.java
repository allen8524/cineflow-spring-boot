package com.cineflow.config;

import com.cineflow.domain.Theater;
import com.cineflow.repository.TheaterRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;

import java.util.HashSet;
import java.util.Set;

@Configuration
@Profile("dev")
public class TheaterBranchInitializer {

    @Bean
    @Order(20)
    CommandLineRunner initTheaterBranches(TheaterRepository repository) {
        return args -> {
            Set<BranchKey> existing = new HashSet<>();
            repository.findAll().forEach(theater ->
                    existing.add(new BranchKey(theater.getRegion(), theater.getName())));
            var missing = CinemaBranchDirectory.REGIONS.stream()
                    .flatMap(region -> region.branches().stream()
                            .map(name -> new BranchKey(region.name(), name)))
                    .filter(existing::add)
                    .map(branch -> Theater.builder().name(branch.name()).region(branch.region())
                            .location(branch.region()).build())
                    .toList();
            if (!missing.isEmpty()) {
                repository.saveAll(missing);
            }
        };
    }

    private record BranchKey(String region, String name) {}
}
