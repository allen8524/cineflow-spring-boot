package com.cineflow.controller;

import com.cineflow.service.TheaterService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequiredArgsConstructor
public class SupportController {

    private static final LocalDate NOTICE_DATE = LocalDate.of(2026, 12, 8);
    private static final List<Notice> NOTICES = List.of(
            new Notice(3, "general", "온라인 예매 취소 안내", NOTICE_DATE, true, List.of(
                    "온라인 예매는 상영 시작 전까지만 취소할 수 있습니다.",
                    "회원은 내 예매내역을, 비회원은 예매번호와 예매 시 입력한 연락처로 예매 조회를 이용해 주세요.",
                    "해당 예매의 상세 화면에서 취소 가능 여부와 처리 결과를 확인할 수 있습니다.")),
            new Notice(2, "general", "비회원 예매 조회 안내", NOTICE_DATE, false, List.of(
                    "비회원도 예매번호와 예매할 때 입력한 연락처로 예매를 확인할 수 있습니다.",
                    "예매내역에서 비회원 예매 조회를 선택한 뒤 두 정보를 입력해 주세요.",
                    "예매번호는 예매 완료 화면에서 확인할 수 있습니다.")),
            new Notice(1, "cinema", "영화관별 상영시간표 확인 안내", NOTICE_DATE, false, List.of(
                    "상영시간표에서 영화관과 날짜를 선택하면 해당 지점의 회차를 확인할 수 있습니다.",
                    "선택한 날짜에 회차가 없다면 같은 지점의 다른 날짜나 가까운 영화관을 확인해 주세요.")));

    private final TheaterService theaterService;

    @GetMapping("/support")
    public String support(Model model) {
        model.addAttribute("supportTheaters", theaterService.getAllTheaters());
        model.addAttribute("supportNotices", NOTICES);
        return "support/index";
    }

    @GetMapping("/support/notices/{id}")
    public String notice(@PathVariable int id, Model model) {
        Notice notice = NOTICES.stream().filter(item -> item.id() == id).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        int index = NOTICES.indexOf(notice);
        model.addAttribute("notice", notice);
        model.addAttribute("newerNotice", index > 0 ? NOTICES.get(index - 1) : null);
        model.addAttribute("olderNotice", index + 1 < NOTICES.size() ? NOTICES.get(index + 1) : null);
        return "support/notice";
    }

    @GetMapping("/support.html")
    public String legacySupport() {
        return "redirect:/support";
    }

    public record Notice(int id, String category, String title, LocalDate publishedOn,
                         boolean pinned, List<String> paragraphs) {
        public String scope() {
            return category.equals("cinema") ? "영화관" : "전체";
        }

        public String searchText() {
            return String.join(" ", paragraphs);
        }
    }
}
