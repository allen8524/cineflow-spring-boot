package com.cineflow.config;

import com.cineflow.domain.Theater;
import com.cineflow.repository.TheaterRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TheaterBranchInitializerTest {

    @Test
    void importsOnlyMissingBranchesAndDoesNotReplaceExistingTheater() throws Exception {
        TheaterRepository repository = mock(TheaterRepository.class);
        Theater existing = Theater.builder().id(42L).name("노원").region("서울")
                .location("기존 주소").active(false).build();
        List<Theater> theaters = new ArrayList<>(List.of(existing));
        when(repository.findAll()).thenAnswer(invocation -> List.copyOf(theaters));
        when(repository.saveAll(any())).thenAnswer(invocation -> {
            List<Theater> saved = invocation.getArgument(0);
            theaters.addAll(saved);
            return saved;
        });

        var initializer = new TheaterBranchInitializer().initTheaterBranches(repository);
        initializer.run();
        initializer.run();

        assertThat(theaters).hasSize(132);
        assertThat(theaters.stream().filter(theater -> theater.getName().equals("노원")).toList())
                .containsExactly(existing);
        assertThat(existing.getLocation()).isEqualTo("기존 주소");
        assertThat(existing.isActive()).isFalse();
        assertThat(theaters).allMatch(theater -> theater.getScreens().isEmpty());
        verify(repository, times(1)).saveAll(any());
    }
}
