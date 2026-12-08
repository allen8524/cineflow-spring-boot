package com.cineflow.config;

import com.cineflow.domain.Movie;
import com.cineflow.domain.MovieStatus;
import com.cineflow.domain.Schedule;
import com.cineflow.domain.Screen;
import com.cineflow.domain.Theater;
import com.cineflow.dto.PublicMovieMetadataDto;
import com.cineflow.repository.MovieRepository;
import com.cineflow.repository.ScheduleRepository;
import com.cineflow.repository.ScreenRepository;
import com.cineflow.repository.TheaterRepository;
import com.cineflow.service.PublicMovieMetadataService;
import com.cineflow.service.SeatService;
import com.cineflow.service.TmdbClient;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DevelopmentTimetableCoverageTest {
    @Test
    void tomorrowHasEveryCurrentMovieAndNoUpcomingMovie() throws Exception {
        var movies = mock(MovieRepository.class);
        var theaters = mock(TheaterRepository.class);
        var screens = mock(ScreenRepository.class);
        var schedules = mock(ScheduleRepository.class);
        var metadata = mock(PublicMovieMetadataService.class);
        var seats = mock(SeatService.class);
        var transaction = mock(TransactionTemplate.class);
        var source = mock(TmdbClient.class);
        var ids = new AtomicLong(100);
        var written = new ArrayList<Schedule>();
        var playing = IntStream.rangeClosed(1, 12)
                .mapToObj(id -> publicMovie(id, MovieStatus.NOW_SHOWING)).toList();
        when(metadata.getKoreanProgram()).thenReturn(new PublicMovieMetadataService.KoreanProgram(
                playing, List.of(publicMovie(999L, MovieStatus.COMING_SOON))));
        when(theaters.findAllByActiveTrueOrderByRegionAscNameAsc())
                .thenReturn(List.of(Theater.builder().id(1L).name("검증 극장").build()));
        when(transaction.execute(any())).thenAnswer(invocation ->
                invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
        when(movies.save(any(Movie.class))).thenAnswer(invocation -> {
            Movie movie = invocation.getArgument(0);
            movie.setId(ids.incrementAndGet());
            return movie;
        });
        when(screens.save(any(Screen.class))).thenAnswer(invocation -> {
            Screen screen = invocation.getArgument(0);
            screen.setId(ids.incrementAndGet());
            return screen;
        });
        when(schedules.saveAll(any())).thenAnswer(invocation -> {
            List<Schedule> records = invocation.getArgument(0);
            records.forEach(record -> record.setId(ids.incrementAndGet()));
            written.addAll(records);
            return records;
        });
        var tomorrow = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1);
        new DataInitializer().initDevelopmentTimetable(movies, theaters, screens, schedules, metadata, seats, transaction, source)
                .run();
        assertThat(written.stream().filter(show -> show.getStartTime().toLocalDate().equals(tomorrow))
                .map(show -> show.getMovie().getTmdbId()).distinct().sorted().toList())
                .containsExactlyElementsOf(playing.stream().map(PublicMovieMetadataDto::getTmdbId).toList());
        assertThat(written).noneMatch(show -> show.getMovie().getTmdbId() == 999L);
        verify(metadata).invalidateKoreanProgram();
        verify(seats).registerDevelopmentSchedules(written.stream().map(Schedule::getId).toList());
    }

    private PublicMovieMetadataDto publicMovie(long id, MovieStatus status) {
        return PublicMovieMetadataDto.builder().tmdbId(id).title("검증 영화 " + id)
                .status(status).liveMetadata(true).runtimeMinutes(120).build();
    }
}
