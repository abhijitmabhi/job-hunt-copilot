package com.ama.jobhuntcopilot.dto;

import com.ama.jobhuntcopilot.entity.FitReport;
import java.time.Instant;

public record FitReportSummary(
        Long id, String title, String company, FitVerdict verdict, Double score, Instant createdAt) {
    public static FitReportSummary fromEntity(FitReport fitReport) {
        return new FitReportSummary(
                fitReport.getId(),
                fitReport.getJobPosting().getTitle(),
                fitReport.getJobPosting().getCompany(),
                fitReport.getVerdict(),
                fitReport.getScore(),
                fitReport.getCreatedAt());
    }
}
