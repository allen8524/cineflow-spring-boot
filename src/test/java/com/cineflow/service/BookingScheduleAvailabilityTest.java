package com.cineflow.service;

import com.cineflow.domain.Schedule;
import com.cineflow.dto.BookingRequestDto;
import com.cineflow.repository.ScheduleRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BookingScheduleAvailabilityTest {

    private final ScheduleRepository schedules = mock(ScheduleRepository.class);
    private final Schedule expired = Schedule.builder()
            .id(7L).active(true).startTime(LocalDateTime.now().minusMinutes(1)).build();

    @Test
    void publicPagesExcludeStartedShowtimes() {
        when(schedules.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(expired));
        when(schedules.findByActiveTrueOrderByStartTimeAsc()).thenReturn(List.of(expired));
        ScheduleService service = new ScheduleService(schedules, null, null, null, null);

        assertThat(service.findScheduleView(7L)).isEmpty();
        assertThat(service.getAllScheduleViews()).isEmpty();
    }

    @Test
    void checkoutRejectsAShowtimeThatStartedAfterTheSeatPageWasOpened() {
        when(schedules.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(expired));
        BookingService service = new BookingService(null, null, schedules, null, null, null);
        BookingRequestDto request = new BookingRequestDto();
        request.setScheduleId(7L);

        assertThatThrownBy(() -> service.createBookingSummary(request))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("이미 시작된 회차");
        assertThatThrownBy(() -> service.completeBooking(request))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("이미 시작된 회차");
    }
}
