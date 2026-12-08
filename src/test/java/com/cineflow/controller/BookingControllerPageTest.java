package com.cineflow.controller;

import com.cineflow.domain.Booking;
import com.cineflow.domain.BookingStatus;
import com.cineflow.domain.MovieStatus;
import com.cineflow.domain.Theater;
import com.cineflow.domain.Payment;
import com.cineflow.domain.PaymentStatus;
import com.cineflow.dto.MovieViewDto;
import com.cineflow.dto.ScheduleViewDto;
import com.cineflow.service.BookingService;
import com.cineflow.service.MovieService;
import com.cineflow.service.ScheduleService;
import com.cineflow.service.SeatService;
import com.cineflow.service.TheaterService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasProperty;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@ExtendWith(MockitoExtension.class)
class BookingControllerPageTest {

    @Mock
    private BookingService bookingService;

    @Mock
    private MovieService movieService;

    @Mock
    private TheaterService theaterService;

    @Mock
    private ScheduleService scheduleService;

    @Mock
    private SeatService seatService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                        new BookingController(bookingService, movieService, theaterService, scheduleService, seatService)
                )
                .build();
    }

    @Test
    void bookingRendersSuccessfullyWithBookableMovies() throws Exception {
        MovieViewDto movie = MovieViewDto.builder()
                .id(1L)
                .title("Booking Movie")
                .status(MovieStatus.NOW_SHOWING)
                .bookingOpen(true)
                .active(true)
                .build();
        LocalDate availableDate = LocalDate.of(2026, 4, 29);
        ScheduleViewDto schedule = ScheduleViewDto.builder()
                .scheduleId(77L)
                .movieId(1L)
                .movieTitle("Booking Movie")
                .theaterId(3L)
                .theaterName("CineFlow 강남")
                .screenName("1관")
                .screenType("IMAX")
                .startTime(LocalDateTime.of(2026, 4, 29, 19, 40))
                .endTime(LocalDateTime.of(2026, 4, 29, 21, 40))
                .price(22000)
                .availableSeats(100)
                .totalSeats(120)
                .build();

        when(movieService.getBookableMovieViews()).thenReturn(List.of(movie));
        when(theaterService.getTheatersForMovie(1L)).thenReturn(List.of());
        when(scheduleService.getAvailableDates(1L, null)).thenReturn(List.of(availableDate));
        when(scheduleService.getSchedulesForMovieAndTheaterAndDate(1L, null, availableDate)).thenReturn(List.of(schedule));

        mockMvc.perform(get("/booking").param("view", "movie"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/quick"))
                .andExpect(model().attribute("movies", List.of(movie)))
                .andExpect(model().attribute("selectedMovie", hasProperty("id", is(1L))))
                .andExpect(model().attribute("availableDates", List.of(availableDate)))
                .andExpect(model().attribute("schedules", List.of(schedule)))
                .andExpect(model().attribute("selectedSchedule", hasProperty("scheduleId", is(77L))));
    }

    @Test
    void bookingPrefersMovieWithAvailableSchedulesByDefault() throws Exception {
        MovieViewDto firstMovie = MovieViewDto.builder()
                .id(7L)
                .title("No Schedule Movie")
                .status(MovieStatus.NOW_SHOWING)
                .bookingOpen(true)
                .active(true)
                .build();
        MovieViewDto secondMovie = MovieViewDto.builder()
                .id(1L)
                .title("Available Movie")
                .status(MovieStatus.NOW_SHOWING)
                .bookingOpen(true)
                .active(true)
                .build();
        LocalDate availableDate = LocalDate.of(2026, 4, 29);

        when(movieService.getBookableMovieViews()).thenReturn(List.of(firstMovie, secondMovie));
        when(scheduleService.getAvailableDates(7L, null)).thenReturn(List.of());
        when(scheduleService.getAvailableDates(1L, null)).thenReturn(List.of(availableDate));
        when(theaterService.getTheatersForMovie(1L)).thenReturn(List.of());
        when(scheduleService.getSchedulesForMovieAndTheaterAndDate(1L, null, availableDate)).thenReturn(List.of());

        mockMvc.perform(get("/booking").param("view", "movie"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/quick"))
                .andExpect(model().attribute("selectedMovie", hasProperty("id", is(1L))))
                .andExpect(model().attribute("selectedDate", is(availableDate)));
    }

    @Test
    void cinemaTimetableOpensAtTheaterWithPublishedSchedulesAndGroupsMovies() throws Exception {
        MovieViewDto movie = MovieViewDto.builder().id(1L).title("Available Movie").build();
        Theater neighbor = Theater.builder().id(2L).name("Neighbor").region("East").build();
        Theater selected = Theater.builder().id(3L).name("Selected").region("West").build();
        LocalDate date = LocalDate.of(2026, 4, 29);
        ScheduleViewDto displayable = ScheduleViewDto.builder().scheduleId(77L).movieId(1L)
                .movieTitle("Available Movie").theaterId(3L).startTime(date.atTime(19, 40)).build();
        ScheduleViewDto hidden = ScheduleViewDto.builder().scheduleId(78L).movieId(2L)
                .movieTitle("Hidden Movie").theaterId(3L).startTime(date.atTime(20, 40)).build();
        when(movieService.getBookableMovieViews()).thenReturn(List.of(movie));
        when(theaterService.getAllTheaters()).thenReturn(List.of(neighbor, selected));
        when(scheduleService.getAllScheduleViews()).thenReturn(List.of(displayable, hidden));

        mockMvc.perform(get("/booking"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("timetableView", "cinema"))
                .andExpect(model().attribute("selectedTheater", selected))
                .andExpect(model().attribute("availableDates", List.of(date)))
                .andExpect(model().attribute("timetableGroups", List.of(
                        new BookingController.TimetableGroup("Available Movie", 1L, displayable.getAgeBadgeText(),
                                displayable.getAgeBadgeCssClass(), List.of(new BookingController.TimetableFormat(
                                displayable.getScreenTypeText(), List.of(displayable)))))));

        mockMvc.perform(get("/booking").param("view", "cinema").param("region", "East"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedTheater", neighbor))
                .andExpect(model().attribute("timetableGroups", List.of()));
    }

    @Test
    void cinemaRegionsUseReferenceOrderAndCountRegisteredTheaters() throws Exception {
        Theater seoul = Theater.builder().id(4L).name("노원").region("서울").build();
        Theater secondSeoul = Theater.builder().id(5L).name("월드타워").region("서울").build();
        Theater gangwon = Theater.builder().id(6L).name("강릉").region("강원").build();
        Theater gyeonggi = Theater.builder().id(7L).name("수원").region("경기/인천").build();
        when(theaterService.getAllTheaters()).thenReturn(List.of(gangwon, gyeonggi, seoul, secondSeoul));

        mockMvc.perform(get("/booking").param("view", "cinema"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("regions", List.of("서울", "경기/인천", "강원")))
                .andExpect(model().attribute("regionCounts", java.util.Map.of("서울", 2L, "경기/인천", 1L, "강원", 1L)))
                .andExpect(model().attribute("selectedTheater", seoul));
    }

    @Test
    void registeredBranchUsesTheaterIdAndKeepsDateSelectionWithoutInventingSchedules() throws Exception {
        LocalDate tomorrow = LocalDate.now(java.time.ZoneId.of("Asia/Seoul")).plusDays(1);
        Theater nowon = Theater.builder().id(132L).name("노원").region("서울").build();
        Theater other = Theater.builder().id(133L).name("서귀포").region("제주").build();
        when(theaterService.getAllTheaters()).thenReturn(List.of(nowon, other));

        mockMvc.perform(get("/booking").param("view", "cinema")
                        .param("region", "서울").param("theaterId", "132").param("date", tomorrow.toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedTheater", nowon))
                .andExpect(model().attribute("theaters", List.of(nowon)))
                .andExpect(model().attribute("calendarDates", org.hamcrest.Matchers.hasSize(14)))
                .andExpect(model().attribute("selectedDate", tomorrow))
                .andExpect(model().attribute("timetableGroups", List.of()));

        mockMvc.perform(get("/booking").param("view", "cinema")
                        .param("region", "서울").param("branch", "노원"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("selectedTheater", nowon));
    }

    @Test
    void bookingExplainsWhenRequestedMovieCanNoLongerBeBooked() throws Exception {
        MovieViewDto availableMovie = MovieViewDto.builder().id(1L).title("Available Movie").build();
        when(movieService.getBookableMovieViews()).thenReturn(List.of(availableMovie));

        mockMvc.perform(get("/booking").param("movieId", "99"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/quick"))
                .andExpect(model().attribute("selectedMovie", availableMovie))
                .andExpect(model().attributeExists("errorMessage"));
    }

    @Test
    void legacyBookingRedirectsToCanonicalRoute() throws Exception {
        mockMvc.perform(get("/booking.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking"));
    }

    @Test
    void legacySeatRedirectsToCanonicalRoute() throws Exception {
        mockMvc.perform(get("/booking-seat.html").param("scheduleId", "10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/seat?scheduleId=10"));
    }

    @Test
    void legacyPaymentRedirectsToCanonicalRoute() throws Exception {
        mockMvc.perform(get("/booking-payment.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/payment"));
    }

    @Test
    void legacyCompleteRedirectsToCanonicalRoute() throws Exception {
        mockMvc.perform(get("/booking-complete.html").param("bookingCode", "CF20260429-1940-ABCD"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/complete?bookingCode=CF20260429-1940-ABCD"));
    }

    @Test
    void legacyHistoryRedirectsWithoutPuttingThePhoneInTheUrl() throws Exception {
        mockMvc.perform(get("/booking-history.html")
                        .param("bookingCode", "CF20260429-1940-ABCD")
                        .param("customerPhone", "010-1234-5678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/history?bookingCode=CF20260429-1940-ABCD"));
    }

    @Test
    void seatRedirectsToBookingWhenScheduleIdIsMissing() throws Exception {
        mockMvc.perform(get("/booking/seat"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking"));
    }

    @Test
    void seatRedirectsToBookingWhenScheduleIdIsInvalid() throws Exception {
        when(scheduleService.findScheduleView(999L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/booking/seat").param("scheduleId", "999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void seatRendersSuccessfullyWhenScheduleExists() throws Exception {
        ScheduleViewDto schedule = ScheduleViewDto.builder()
                .scheduleId(77L)
                .movieId(1L)
                .movieTitle("Booking Movie")
                .theaterId(3L)
                .theaterName("CineFlow 강남")
                .screenName("1관")
                .screenType("IMAX")
                .startTime(LocalDateTime.of(2026, 4, 29, 19, 40))
                .endTime(LocalDateTime.of(2026, 4, 29, 21, 40))
                .price(22000)
                .availableSeats(100)
                .totalSeats(120)
                .build();

        when(scheduleService.findScheduleView(77L)).thenReturn(Optional.of(schedule));
        when(seatService.getSeatLayout(77L)).thenReturn(List.of());
        when(seatService.getReservedSeatCodes(77L)).thenReturn(List.of());

        mockMvc.perform(get("/booking/seat")
                        .param("scheduleId", "77")
                        .param("adultCount", "1")
                        .param("teenCount", "1")
                        .param("seatCodes", "A1,A2"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/seat"))
                .andExpect(model().attributeExists("selectedSchedule"))
                .andExpect(model().attributeExists("seatRows"))
                .andExpect(model().attributeExists("baseSeatPrice"))
                .andExpect(model().attribute("bookingRequest", hasProperty("peopleCount", is(2))))
                .andExpect(model().attribute("bookingRequest", hasProperty("seatCodes", is(List.of("A1", "A2")))));
    }

    @Test
    void completeRendersSuccessfullyWithReservationNumberAlias() throws Exception {
        Booking booking = sampleBooking("CF20260429-1940-ABCD", "01012345678");

        MockHttpSession session = verifiedGuestSession(booking);

        mockMvc.perform(get("/booking/complete").session(session).param("reservationNumber", "CF20260429-1940-ABCD"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/complete"))
                .andExpect(model().attribute("booking", booking))
                .andExpect(model().attributeExists("historyUrl"));
    }

    @Test
    void guestReceiptRequiresVerification() throws Exception {
        mockMvc.perform(get("/booking/complete").param("bookingCode", "CF20260429-1940-ABCD"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/complete"))
                .andExpect(model().attribute("booking", org.hamcrest.Matchers.nullValue()))
                .andExpect(model().attributeExists("errorMessage"));
    }

    @Test
    void pastBookingIsNotPresentedAsAnAdmissionTicket() throws Exception {
        String code = "CF20260429-1940-ABCD";
        Booking booking = sampleBooking(code, "01000001111");
        booking.setStartTime(LocalDateTime.now().minusDays(1));
        MockHttpSession session = verifiedGuestSession(booking);

        mockMvc.perform(get("/booking/complete").session(session).param("bookingCode", code))
                .andExpect(status().isOk())
                .andExpect(model().attribute("upcomingAdmission", false))
                .andExpect(model().attribute("refundCompleted", false));
    }

    @Test
    void canceledBookingOnlyShowsRefundWhenPaymentIsCanceled() throws Exception {
        String code = "CF20260429-1940-ABCD";
        Booking booking = sampleBooking(code, "01000001111");
        booking.setStatus(BookingStatus.CANCELED);
        booking.setPayment(Payment.builder().paymentStatus(PaymentStatus.PAID).amount(22000).build());
        MockHttpSession session = verifiedGuestSession(booking);

        mockMvc.perform(get("/booking/complete").session(session).param("bookingCode", code))
                .andExpect(model().attribute("upcomingAdmission", false))
                .andExpect(model().attribute("refundCompleted", false));

        booking.getPayment().setPaymentStatus(PaymentStatus.CANCELED);
        mockMvc.perform(get("/booking/complete").session(session).param("bookingCode", code))
                .andExpect(model().attribute("refundCompleted", true));
    }

    @Test
    void guestCancellationReturnsToTheUpdatedReceiptWhenNoRedirectIsProvided() throws Exception {
        String code = "CF20260429-1940-ABCD";
        Booking booking = sampleBooking(code, "01000001111");
        MockHttpSession session = verifiedGuestSession(booking);
        when(bookingService.cancelVerifiedGuestBooking(code, "사용자 요청")).thenReturn(booking);

        mockMvc.perform(post("/booking/cancel").session(session).param("bookingCode", code).param("cancelReason", "사용자 요청"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/complete?bookingCode=" + code))
                .andExpect(flash().attributeExists("successMessage"));
    }

    @Test
    void completeRendersEmptyStateWhenLookupIsMissing() throws Exception {
        mockMvc.perform(get("/booking/complete"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/complete"))
                .andExpect(model().attributeDoesNotExist("errorMessage"))
                .andExpect(model().attribute("booking", org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void historyKeepsPrefilledBookingCodeUntilPhoneIsEntered() throws Exception {
        mockMvc.perform(get("/booking/history").param("bookingCode", "CF20260429-1940-ABCD"))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/history"))
                .andExpect(model().attribute("lookupBookingCode", "CF20260429-1940-ABCD"))
                .andExpect(model().attribute("guestLookupRequired", true))
                .andExpect(model().attribute("currentBookingCount", 0))
                .andExpect(model().attributeDoesNotExist("errorMessage"));
    }

    @Test
    void historyRendersGuestLookupWhenPhoneMatches() throws Exception {
        Booking booking = sampleBooking("CF20260429-1940-ABCD", "01012345678");

        MockHttpSession session = verifiedGuestSession(booking);

        mockMvc.perform(get("/booking/history").session(session).param("bookingCode", booking.getBookingCode()))
                .andExpect(status().isOk())
                .andExpect(view().name("booking/history"))
                .andExpect(model().attribute("currentBookingCount", 1))
                .andExpect(model().attribute("viewMode", "guest"))
                .andExpect(model().attribute("isGuestLookup", true));
    }

    @Test
    void historyShowsMessageWhenGuestPhoneDoesNotMatch() throws Exception {
        mockMvc.perform(post("/booking/history")
                        .param("bookingCode", "CF20260429-1940-ABCD")
                        .param("customerPhone", "010-0000-0000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/history"))
                .andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void myBookingsRedirectsToLoginWhenUserIsMissing() throws Exception {
        mockMvc.perform(get("/mypage/bookings"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void guestCancellationRequiresAVerifiedSession() throws Exception {
        mockMvc.perform(post("/booking/cancel").param("bookingCode", "CF20260429-1940-ABCD"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/booking/history?bookingCode=CF20260429-1940-ABCD"))
                .andExpect(flash().attributeExists("errorMessage"));
        org.mockito.Mockito.verifyNoInteractions(bookingService);
    }

    @Test
    void checkoutGrantsAccessToTheNewGuestBooking() throws Exception {
        Booking booking = sampleBooking("CF20260429-1940-ABCD", "01012345678");
        when(bookingService.completeBooking(org.mockito.ArgumentMatchers.any(com.cineflow.dto.BookingRequestDto.class),
                org.mockito.ArgumentMatchers.isNull())).thenReturn(booking);
        when(bookingService.findGuestBookingByCode(booking.getBookingCode())).thenReturn(Optional.of(booking));

        MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/booking/complete"))
                .andExpect(redirectedUrl("/booking/complete?bookingCode=" + booking.getBookingCode()))
                .andReturn().getRequest().getSession(false);
        mockMvc.perform(get("/booking/complete").session(session).param("bookingCode", booking.getBookingCode()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("booking", booking));
    }

    private MockHttpSession verifiedGuestSession(Booking booking) throws Exception {
        String code = booking.getBookingCode();
        String phone = "010-1234-5678";
        when(bookingService.verifyGuestBooking(code, phone)).thenReturn(Optional.of(booking));
        MockHttpSession session = (MockHttpSession) mockMvc.perform(post("/booking/history")
                        .param("bookingCode", " " + code.toLowerCase(java.util.Locale.ROOT) + " ")
                        .param("customerPhone", phone))
                .andExpect(redirectedUrl("/booking/history?bookingCode=" + code))
                .andReturn().getRequest().getSession(false);
        org.mockito.Mockito.lenient().when(bookingService.findGuestBookingByCode(code)).thenReturn(Optional.of(booking));
        return session;
    }

    private Booking sampleBooking(String bookingCode, String customerPhone) {
        return Booking.builder()
                .bookingCode(bookingCode)
                .customerName("Codex Tester")
                .customerPhone(customerPhone)
                .movieTitle("Booking Movie")
                .theaterName("CineFlow Gangnam")
                .screenName("1관")
                .screenType("IMAX")
                .seatNames("A1")
                .peopleCount(1)
                .totalPrice(22000)
                .startTime(LocalDateTime.now().plusDays(1))
                .endTime(LocalDateTime.now().plusDays(1).plusHours(2))
                .status(BookingStatus.BOOKED)
                .build();
    }
}
