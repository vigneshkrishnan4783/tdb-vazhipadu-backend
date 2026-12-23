package com.tdb.vazhipadu.report.api;

import com.tdb.vazhipadu.report.api.dto.DailyCollectionReportResponse;
import com.tdb.vazhipadu.report.service.DailyCollectionService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/temples/{templeId}/reports")
public class ReportController {

    private final DailyCollectionService dailyCollectionService;

    public ReportController(DailyCollectionService dailyCollectionService) {
        this.dailyCollectionService = dailyCollectionService;
    }

    @GetMapping("/daily-collection")
    public DailyCollectionReportResponse getDailyCollection(
            @PathVariable Long templeId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return dailyCollectionService.getDailyCollection(templeId, date);
    }
}
