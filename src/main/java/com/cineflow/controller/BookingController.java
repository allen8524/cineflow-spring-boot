package com.cineflow.controller;

import com.cineflow.domain.Booking;
import com.cineflow.domain.BookingStatus;
import com.cineflow.domain.PaymentMethod;
import com.cineflow.domain.PaymentStatus;
import com.cineflow.domain.Theater;
import com.cineflow.domain.User;
import com.cineflow.dto.BookingRequestDto;
import com.cineflow.dto.BookingSummaryDto;
import com.cineflow.dto.MovieViewDto;
import com.cineflow.dto.PaymentResultDto;
import com.cineflow.dto.ScheduleViewDto;
import com.cineflow.security.AuthenticatedUser;
import com.cineflow.service.BookingService;
import com.cineflow.service.MovieService;
import com.cineflow.service.ScheduleService;
import com.cineflow.service.SeatService;
import com.cineflow.service.TheaterService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Controller
@RequiredArgsConstructor
@RequestMapping
public class BookingController {

    private static final List<String> REGION_ORDER = List.of(
            "서울", "경기/인천", "충청/대전", "전라/광주", "경북/대구", "경남/부산/울산", "강원", "제주"
    );

    private final BookingService bookingService;
    private final MovieService movieService;
    private final TheaterService theaterService;
    private final ScheduleService scheduleService;
    private final SeatService seatService;

    @GetMapping("/booking")
    public String booking(
            @RequestParam(required = false) String view,
            @RequestParam(required = false) String region,
            @RequestParam(required = false) String branch,
            @RequestParam(required = false) Long movieId,
            @RequestParam(required = false) Long theaterId,
            @RequestParam(required = false) Long scheduleId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            Model model
    ) {
        ScheduleViewDto scheduleFromRequest = scheduleService.findScheduleView(scheduleId).orElse(null);

        if (movieId == null && scheduleFromRequest != null) {
            movieId = scheduleFromRequest.getMovieId();
        }
        if (theaterId == null && scheduleFromRequest != null) {
            theaterId = scheduleFromRequest.getTheaterId();
        }
        if (date == null && scheduleFromRequest != null) {
            date = scheduleFromRequest.getShowDate();
        }

        List<MovieViewDto> movies = movieService.getBookableMovieViews();
        if ("cinema".equals(view) || (!"movie".equals(view) && movieId == null)) {
            return renderCinemaTimetable(movies, theaterId, region, branch, date, model);
        }

        MovieViewDto selectedMovie = resolveSelectedMovie(movies, movieId);
        if (movieId != null && (selectedMovie == null || !movieId.equals(selectedMovie.getId()))
                && !model.containsAttribute("errorMessage")) {
            model.addAttribute("errorMessage", "선택한 영화는 현재 온라인 예매가 불가능해요. 다른 영화를 선택해 주세요.");
        }
        List<Theater> theaters = selectedMovie != null
                ? theaterService.getTheatersForMovie(selectedMovie.getId())
                : theaterService.getAllTheaters();
        Theater selectedTheater = resolveSelectedTheater(theaters, theaterId);

        List<LocalDate> availableDates = selectedMovie != null
                ? scheduleService.getAvailableDates(selectedMovie.getId(), selectedTheater != null ? selectedTheater.getId() : null)
                : List.of();
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        List<LocalDate> calendarDates = timetableCalendarDates(availableDates, today);
        LocalDate selectedDate = resolveTimetableDate(availableDates, calendarDates, date);

        List<ScheduleViewDto> schedules = selectedMovie != null
                ? scheduleService.getSchedulesForMovieAndTheaterAndDate(
                selectedMovie.getId(),
                selectedTheater != null ? selectedTheater.getId() : null,
                selectedDate
        )
                : List.of();

        ScheduleViewDto selectedSchedule = resolveSelectedSchedule(schedules, scheduleId);

        model.addAttribute("timetableView", "movie");
        model.addAttribute("timetableGroups", timetableGroups(schedules, false));
        model.addAttribute("movies", movies);
        model.addAttribute("selectedMovie", selectedMovie);
        model.addAttribute("theaters", theaters);
        model.addAttribute("regions", theaters.stream().map(Theater::getRegion).distinct().toList());
        model.addAttribute("selectedTheater", selectedTheater);
        model.addAttribute("availableDates", availableDates);
        model.addAttribute("calendarDates", calendarDates);
        model.addAttribute("calendarToday", today);
        model.addAttribute("calendarLocale", java.util.Locale.KOREAN);
        model.addAttribute("selectedDate", selectedDate);
        model.addAttribute("schedules", schedules);
        model.addAttribute("selectedSchedule", selectedSchedule);
        return "booking/quick";
    }

    private String renderCinemaTimetable(List<MovieViewDto> movies, Long theaterId, String region,
                                         String branch, LocalDate date, Model model) {
        List<Theater> theaters = theaterService.getAllTheaters();
        Theater requestedTheater = resolveSelectedTheater(theaters, theaterId);
        Map<String, Long> regionCounts = theaters.stream().map(Theater::getRegion)
                .filter(StringUtils::hasText).collect(Collectors.groupingBy(name -> name, Collectors.counting()));
        List<String> regions = regionCounts.keySet().stream()
                .sorted(Comparator.comparingInt((String name) -> {
                    int position = REGION_ORDER.indexOf(name);
                    return position >= 0 ? position : REGION_ORDER.size();
                }).thenComparing(Comparator.naturalOrder())).toList();
        String selectedRegion = requestedTheater != null ? requestedTheater.getRegion()
                : region != null && regions.contains(region) ? region : null;
        var movieIds = movies.stream().map(MovieViewDto::getId).collect(Collectors.toSet());
        List<ScheduleViewDto> source = requestedTheater == null
                ? scheduleService.getAllScheduleViews()
                : scheduleService.getSchedulesForTheater(requestedTheater.getId());
        List<ScheduleViewDto> published = source.stream()
                .filter(show -> movieIds.contains(show.getMovieId())).toList();
        var venuesWithShows = published.stream().map(ScheduleViewDto::getTheaterId).collect(Collectors.toSet());
        if (selectedRegion == null) {
            var regionsWithShows = theaters.stream().filter(theater -> venuesWithShows.contains(theater.getId()))
                    .map(Theater::getRegion).collect(Collectors.toSet());
            selectedRegion = regions.stream().filter(regionsWithShows::contains).findFirst()
                    .orElse(regions.isEmpty() ? null : regions.get(0));
        }
        String currentRegion = selectedRegion;
        List<Theater> regionalTheaters = theaters.stream()
                .filter(theater -> currentRegion == null || Objects.equals(theater.getRegion(), currentRegion)).toList();
        Theater legacyTheater = branch == null ? null : regionalTheaters.stream()
                .filter(theater -> branch.equals(theater.getName())).findFirst().orElse(null);
        Theater selectedTheater = requestedTheater != null ? requestedTheater
                : legacyTheater != null ? legacyTheater
                : regionalTheaters.stream().filter(theater -> venuesWithShows.contains(theater.getId())).findFirst()
                .orElse(regionalTheaters.isEmpty() ? null : regionalTheaters.get(0));
        List<ScheduleViewDto> theaterShows = selectedTheater == null ? List.of()
                : published.stream().filter(show -> selectedTheater.getId().equals(show.getTheaterId())).toList();
        List<LocalDate> dates = theaterShows.stream().map(ScheduleViewDto::getShowDate)
                .filter(Objects::nonNull).distinct().sorted().toList();
        LocalDate today = LocalDate.now(java.time.ZoneId.of("Asia/Seoul"));
        List<LocalDate> calendarDates = timetableCalendarDates(dates, today);
        LocalDate selectedDate = resolveTimetableDate(dates, calendarDates, date);
        List<ScheduleViewDto> schedules = theaterShows.stream()
                .filter(show -> Objects.equals(selectedDate, show.getShowDate())).toList();

        model.addAttribute("timetableView", "cinema");
        model.addAttribute("timetableGroups", timetableGroups(schedules, true));
        model.addAttribute("movies", movies);
        model.addAttribute("theaters", regionalTheaters);
        model.addAttribute("regions", regions);
        model.addAttribute("selectedRegion", selectedRegion);
        model.addAttribute("regionCounts", regionCounts);
        model.addAttribute("selectedTheater", selectedTheater);
        model.addAttribute("availableDates", dates);
        model.addAttribute("calendarDates", calendarDates);
        model.addAttribute("calendarToday", today);
        model.addAttribute("calendarLocale", java.util.Locale.KOREAN);
        model.addAttribute("selectedDate", selectedDate);
        return "booking/quick";
    }

    private List<LocalDate> timetableCalendarDates(List<LocalDate> publishedDates, LocalDate today) {
        return java.util.stream.Stream.concat(today.datesUntil(today.plusDays(14)), publishedDates.stream())
                .distinct().sorted().toList();
    }

    private LocalDate resolveTimetableDate(List<LocalDate> publishedDates, List<LocalDate> calendarDates, LocalDate date) {
        if (date != null && calendarDates.contains(date)) {
            return date;
        }
        return publishedDates.isEmpty() ? calendarDates.get(0) : publishedDates.get(0);
    }

    private List<TimetableGroup> timetableGroups(List<ScheduleViewDto> schedules, boolean byCinema) {
        return schedules.stream()
                .filter(show -> show.getStartTime() != null)
                .sorted(Comparator.comparing(ScheduleViewDto::getStartTime))
                .collect(Collectors.groupingBy(show -> byCinema ? Objects.requireNonNullElse(show.getMovieId(), 0L)
                        : Objects.requireNonNullElse(show.getTheaterId(), 0L), LinkedHashMap::new, Collectors.toList()))
                .values().stream().map(shows -> {
                    ScheduleViewDto first = shows.get(0);
                    List<TimetableFormat> formats = shows.stream()
                            .collect(Collectors.groupingBy(ScheduleViewDto::getScreenTypeText,
                                    LinkedHashMap::new, Collectors.toList()))
                            .entrySet().stream().map(group -> new TimetableFormat(group.getKey(), group.getValue())).toList();
                    return new TimetableGroup(byCinema ? first.getMovieTitleText() : first.getTheaterName(),
                            first.getMovieId(), first.getAgeBadgeText(), first.getAgeBadgeCssClass(), formats);
                }).toList();
    }

    public record TimetableGroup(String label, Long movieId, String age, String ageClass, List<TimetableFormat> formats) {}
    public record TimetableFormat(String label, List<ScheduleViewDto> shows) {}

    @GetMapping("/booking.html")
    public String legacyBooking(HttpServletRequest request) {
        return redirectWithQuery("/booking", request);
    }

    @GetMapping("/booking/history")
    public String history(
            @RequestParam(required = false) String bookingCode,
            @RequestParam(required = false) String customerPhone,
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            Model model
    ) {
        User currentUser = extractUser(authenticatedUser);
        return renderHistoryPage(currentUser, bookingCode, customerPhone, model, false);
    }

    @GetMapping("/booking-history.html")
    public String legacyHistory(HttpServletRequest request) {
        return redirectWithQuery("/booking/history", request);
    }

    @GetMapping("/mypage/bookings")
    public String myBookings(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            Model model
    ) {
        User currentUser = extractUser(authenticatedUser);
        if (currentUser == null) {
            return "redirect:/login";
        }
        return renderHistoryPage(currentUser, null, null, model, true);
    }

    @GetMapping("/booking/seat")
    public String seat(
            @RequestParam(required = false) Long scheduleId,
            @ModelAttribute("bookingRequest") BookingRequestDto bookingRequest,
            RedirectAttributes redirectAttributes,
            Model model
    ) {
        Long resolvedScheduleId = bookingRequest.getScheduleId() != null ? bookingRequest.getScheduleId() : scheduleId;
        if (resolvedScheduleId == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "상영 회차를 먼저 선택해 주세요.");
            return "redirect:/booking";
        }

        ScheduleViewDto selectedSchedule = scheduleService.findScheduleView(resolvedScheduleId).orElse(null);
        if (selectedSchedule == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "선택한 상영 회차를 찾을 수 없습니다. 다시 선택해 주세요.");
            return "redirect:/booking";
        }

        if (bookingRequest.getScheduleId() == null) {
            bookingRequest.setScheduleId(selectedSchedule.getScheduleId());
        }
        if (bookingRequest.getPeopleCount() == 0) {
            bookingRequest.setAdultCount(1);
            bookingRequest.setTeenCount(0);
            bookingRequest.setSeniorCount(0);
        }

        model.addAttribute("bookingRequest", bookingRequest);
        model.addAttribute("selectedSchedule", selectedSchedule);
        model.addAttribute("seatRows", seatService.getSeatLayout(selectedSchedule.getScheduleId()));
        model.addAttribute("reservedSeatCodes", seatService.getReservedSeatCodes(selectedSchedule.getScheduleId()));
        model.addAttribute("baseSeatPrice", selectedSchedule.getPrice());
        return "booking/seat";
    }

    @GetMapping("/booking-seat.html")
    public String legacySeat(HttpServletRequest request) {
        return redirectWithQuery("/booking/seat", request);
    }

    @PostMapping("/booking/payment")
    public String paymentPost(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @ModelAttribute BookingRequestDto bookingRequest,
            RedirectAttributes redirectAttributes
    ) {
        User currentUser = extractUser(authenticatedUser);
        applyCurrentUserDefaults(bookingRequest, currentUser);
        try {
            bookingService.createBookingSummary(bookingRequest, currentUser);
            addBookingRequestAttributes(bookingRequest, redirectAttributes);
            return "redirect:/booking/payment";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            redirectAttributes.addFlashAttribute("bookingRequest", bookingRequest);
            redirectAttributes.addAttribute("scheduleId", bookingRequest.getScheduleId());
            return "redirect:/booking/seat";
        }
    }

    @GetMapping("/booking/payment")
    public String payment(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @ModelAttribute("bookingRequest") BookingRequestDto bookingRequest,
            Model model
    ) {
        User currentUser = extractUser(authenticatedUser);
        applyCurrentUserDefaults(bookingRequest, currentUser);

        BookingSummaryDto bookingSummary = null;
        if (bookingRequest.getScheduleId() != null && bookingRequest.getSeatCodes() != null && !bookingRequest.getSeatCodes().isEmpty()) {
            try {
                bookingSummary = bookingService.createBookingSummary(bookingRequest, currentUser);
            } catch (IllegalArgumentException | IllegalStateException ex) {
                model.addAttribute("errorMessage", ex.getMessage());
            }
        }

        model.addAttribute("bookingRequest", bookingRequest);
        model.addAttribute("bookingSummary", bookingSummary);
        model.addAttribute("paymentMethods", PaymentMethod.values());
        return "booking/payment";
    }

    @GetMapping("/booking-payment.html")
    public String legacyPayment(HttpServletRequest request) {
        return redirectWithQuery("/booking/payment", request);
    }

    @PostMapping("/booking/complete")
    public String completePost(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @ModelAttribute BookingRequestDto bookingRequest,
            RedirectAttributes redirectAttributes
    ) {
        User currentUser = extractUser(authenticatedUser);
        applyCurrentUserDefaults(bookingRequest, currentUser);
        try {
            Booking booking = bookingService.completeBooking(bookingRequest, currentUser);
            redirectAttributes.addFlashAttribute("successMessage", booking.getBookingCode() + " 예매가 완료되었습니다.");
            redirectAttributes.addAttribute("bookingCode", booking.getBookingCode());
            return "redirect:/booking/complete";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            addBookingRequestFlashAttributes(bookingRequest, redirectAttributes);
            addBookingRequestAttributes(bookingRequest, redirectAttributes);
            return "redirect:/booking/payment";
        }
    }

    @PostMapping("/booking/cancel")
    public String cancel(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) String bookingCode,
            @RequestParam(required = false) String cancelReason,
            @RequestParam(required = false) String redirectTo,
            RedirectAttributes redirectAttributes
    ) {
        User currentUser = extractUser(authenticatedUser);
        try {
            Booking booking = bookingService.cancelBooking(bookingCode, cancelReason, currentUser);
            redirectAttributes.addFlashAttribute("successMessage", booking.getBookingCode() + " 예매가 취소되었습니다.");
            if (isSafeRedirectPath(redirectTo)) {
                return "redirect:" + redirectTo;
            }
            redirectAttributes.addAttribute("bookingCode", booking.getBookingCode());
            return "redirect:/booking/complete";
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            if (bookingCode != null && !bookingCode.isBlank()) {
                redirectAttributes.addAttribute("bookingCode", bookingCode);
                return "redirect:/booking/complete";
            }
            if (isSafeRedirectPath(redirectTo)) {
                return "redirect:" + redirectTo;
            }
            return currentUser != null ? "redirect:/mypage/bookings" : "redirect:/booking/history";
        }
    }

    @GetMapping("/booking/complete")
    public String complete(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) Long bookingId,
            @RequestParam(required = false) String bookingCode,
            @RequestParam(required = false) String reservationNumber,
            Model model
    ) {
        User currentUser = extractUser(authenticatedUser);
        String resolvedBookingCode = StringUtils.hasText(bookingCode) ? bookingCode : reservationNumber;
        Booking booking = bookingId != null
                ? bookingService.findAccessibleBookingById(bookingId, currentUser).orElse(null)
                : bookingService.getAccessibleBookingByCodeOrLatest(resolvedBookingCode, currentUser);
        PaymentResultDto paymentResult = booking != null && booking.getPayment() != null
                ? PaymentResultDto.from(booking, booking.getPayment())
                : null;

        if ((bookingId != null || StringUtils.hasText(resolvedBookingCode)) && booking == null) {
            model.addAttribute("errorMessage", "예매번호에 해당하는 예매를 찾을 수 없거나 접근 권한이 없습니다.");
        }

        model.addAttribute("booking", booking);
        model.addAttribute("paymentResult", paymentResult);
        model.addAttribute("upcomingAdmission", booking != null && !booking.isCanceled()
                && booking.getStatus() != BookingStatus.USED && booking.getStartTime() != null && !booking.isPastShowTime());
        model.addAttribute("refundCompleted", booking != null && booking.isCanceled() && booking.getPayment() != null
                && booking.getPayment().getPaymentStatus() == PaymentStatus.CANCELED);
        model.addAttribute("canCancel", bookingService.canCancel(booking));
        model.addAttribute("historyUrl", resolveHistoryUrl(currentUser, booking));
        return "booking/complete";
    }

    @GetMapping("/booking-complete.html")
    public String legacyComplete(HttpServletRequest request) {
        return redirectWithQuery("/booking/complete", request);
    }

    private String renderHistoryPage(User currentUser, String bookingCode, String customerPhone, Model model, boolean myPage) {
        List<Booking> currentBookings;
        List<Booking> pastBookings;
        List<Booking> canceledBookings;
        Booking previewBooking;
        String historyModeLabel;
        String viewMode = myPage ? "mypage" : "guest";

        if (currentUser != null) {
            currentBookings = bookingService.getCurrentBookingsForUser(currentUser);
            pastBookings = bookingService.getPastBookingsForUser(currentUser);
            canceledBookings = bookingService.getCanceledBookingsForUser(currentUser);
            previewBooking = !currentBookings.isEmpty()
                    ? currentBookings.get(0)
                    : bookingService.getAccessibleBookingByCodeOrLatest(null, currentUser);
            historyModeLabel = currentUser.getName() + "님의 예매내역";
            model.addAttribute("guestLookupMode", false);
        } else if (StringUtils.hasText(bookingCode) && StringUtils.hasText(customerPhone)) {
            Booking guestBooking = bookingService.findAccessibleBookingByCode(bookingCode, null)
                    .filter(booking -> matchesCustomerPhone(booking, customerPhone))
                    .orElse(null);
            currentBookings = new ArrayList<>();
            pastBookings = new ArrayList<>();
            canceledBookings = new ArrayList<>();

            if (guestBooking == null) {
                model.addAttribute("errorMessage", "예매번호에 해당하는 비회원 예매를 찾을 수 없습니다.");
            } else if (guestBooking.getStatus() == com.cineflow.domain.BookingStatus.CANCELED) {
                canceledBookings.add(guestBooking);
            } else if (guestBooking.getStartTime() != null && guestBooking.getStartTime().isAfter(java.time.LocalDateTime.now())) {
                currentBookings.add(guestBooking);
            } else {
                pastBookings.add(guestBooking);
            }

            previewBooking = guestBooking;
            historyModeLabel = "비회원 예매 조회";
            model.addAttribute("guestLookupMode", true);
        } else {
            currentBookings = List.of();
            pastBookings = List.of();
            canceledBookings = List.of();
            previewBooking = null;
            historyModeLabel = "비회원 예매 조회";
            model.addAttribute("guestLookupMode", true);
            model.addAttribute("guestLookupRequired", true);
        }

        model.addAttribute("currentBookings", currentBookings);
        model.addAttribute("pastBookings", pastBookings);
        model.addAttribute("canceledBookings", canceledBookings);
        model.addAttribute("previewBooking", previewBooking);
        model.addAttribute("currentBookingCount", currentBookings.size());
        model.addAttribute("todayBookingCount", currentBookings.stream().filter(booking -> booking.getStartTime() != null && booking.getStartTime().toLocalDate().equals(LocalDate.now())).count());
        model.addAttribute("pastBookingCount", pastBookings.size());
        model.addAttribute("canceledBookingCount", canceledBookings.size());
        model.addAttribute("isMyPage", myPage);
        model.addAttribute("isGuestLookup", currentUser == null && !myPage);
        model.addAttribute("viewMode", viewMode);
        model.addAttribute("member", currentUser);
        model.addAttribute("historyModeLabel", historyModeLabel);
        model.addAttribute("lookupBookingCode", bookingCode);
        model.addAttribute("lookupCustomerPhone", customerPhone);
        return "booking/history";
    }

    private void addBookingRequestAttributes(BookingRequestDto bookingRequest, RedirectAttributes redirectAttributes) {
        redirectAttributes.addAttribute("scheduleId", bookingRequest.getScheduleId());
        if (bookingRequest.getSeatCodes() != null && !bookingRequest.getSeatCodes().isEmpty()) {
            redirectAttributes.addAttribute("seatCodes", String.join(",", bookingRequest.getSeatCodes()));
        }
        redirectAttributes.addAttribute("adultCount", bookingRequest.getAdultCount());
        redirectAttributes.addAttribute("teenCount", bookingRequest.getTeenCount());
        redirectAttributes.addAttribute("seniorCount", bookingRequest.getSeniorCount());
        if (bookingRequest.getCustomerName() != null) {
            redirectAttributes.addAttribute("customerName", bookingRequest.getCustomerName());
        }
        if (bookingRequest.getCustomerPhone() != null) {
            redirectAttributes.addAttribute("customerPhone", bookingRequest.getCustomerPhone());
        }
        if (bookingRequest.getPaymentMethod() != null) {
            redirectAttributes.addAttribute("paymentMethod", bookingRequest.getPaymentMethod());
        }
    }

    private void addBookingRequestFlashAttributes(BookingRequestDto bookingRequest, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("bookingRequest", bookingRequest);
    }

    private MovieViewDto resolveSelectedMovie(List<MovieViewDto> movies, Long movieId) {
        if (movies.isEmpty()) {
            return null;
        }
        if (movieId == null) {
            return movies.stream()
                    .filter(movie -> !scheduleService.getAvailableDates(movie.getId(), null).isEmpty())
                    .findFirst()
                    .orElse(movies.get(0));
        }
        return movies.stream()
                .filter(movie -> movie.getId().equals(movieId))
                .findFirst()
                .orElse(movies.get(0));
    }

    private Theater resolveSelectedTheater(List<Theater> theaters, Long theaterId) {
        if (theaterId == null) {
            return null;
        }
        return theaters.stream()
                .filter(theater -> theater.getId().equals(theaterId))
                .findFirst()
                .orElse(null);
    }

    private LocalDate resolveSelectedDate(List<LocalDate> availableDates, LocalDate date) {
        if (availableDates.isEmpty()) {
            return date;
        }
        if (date != null && availableDates.contains(date)) {
            return date;
        }
        return availableDates.get(0);
    }

    private ScheduleViewDto resolveSelectedSchedule(List<ScheduleViewDto> schedules, Long scheduleId) {
        if (schedules.isEmpty()) {
            return null;
        }
        if (scheduleId == null) {
            return schedules.get(0);
        }
        return schedules.stream()
                .filter(schedule -> schedule.getScheduleId().equals(scheduleId))
                .findFirst()
                .orElse(schedules.get(0));
    }

    private User extractUser(AuthenticatedUser authenticatedUser) {
        return authenticatedUser != null ? authenticatedUser.getUser() : null;
    }

    private void applyCurrentUserDefaults(BookingRequestDto bookingRequest, User currentUser) {
        if (bookingRequest == null || currentUser == null) {
            return;
        }
        if (!StringUtils.hasText(bookingRequest.getCustomerName())) {
            bookingRequest.setCustomerName(currentUser.getName());
        }
        if (!StringUtils.hasText(bookingRequest.getCustomerPhone())) {
            bookingRequest.setCustomerPhone(currentUser.getPhone());
        }
    }

    private String resolveHistoryUrl(User currentUser, Booking booking) {
        if (currentUser != null) {
            return "/mypage/bookings";
        }
        if (booking != null) {
            return "/booking/history?bookingCode=" + booking.getBookingCode();
        }
        return "/booking/history";
    }

    private boolean matchesCustomerPhone(Booking booking, String customerPhone) {
        if (!StringUtils.hasText(customerPhone)) {
            return true;
        }
        if (booking == null || !StringUtils.hasText(booking.getCustomerPhone())) {
            return false;
        }
        return normalizePhone(booking.getCustomerPhone()).equals(normalizePhone(customerPhone));
    }

    private String normalizePhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            return "";
        }
        return phone.replaceAll("[^0-9]", "");
    }

    private boolean isSafeRedirectPath(String redirectTo) {
        return StringUtils.hasText(redirectTo)
                && redirectTo.startsWith("/")
                && !redirectTo.startsWith("//")
                && !redirectTo.contains("\r")
                && !redirectTo.contains("\n");
    }

    private String redirectWithQuery(String path, HttpServletRequest request) {
        String queryString = resolveQueryString(request);
        if (!StringUtils.hasText(queryString)) {
            return "redirect:" + path;
        }
        return "redirect:" + path + "?" + queryString;
    }

    private String resolveQueryString(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        String queryString = request.getQueryString();
        if (StringUtils.hasText(queryString)) {
            return queryString;
        }

        Map<String, String[]> parameterMap = request.getParameterMap();
        if (parameterMap == null || parameterMap.isEmpty()) {
            return null;
        }

        return parameterMap.entrySet().stream()
                .flatMap(entry -> {
                    String[] values = entry.getValue();
                    if (values == null || values.length == 0) {
                        return java.util.stream.Stream.of(encodeQueryPart(entry.getKey()) + "=");
                    }
                    return java.util.Arrays.stream(values)
                            .map(value -> encodeQueryPart(entry.getKey()) + "=" + encodeQueryPart(value));
                })
                .reduce((left, right) -> left + "&" + right)
                .orElse(null);
    }

    private String encodeQueryPart(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
