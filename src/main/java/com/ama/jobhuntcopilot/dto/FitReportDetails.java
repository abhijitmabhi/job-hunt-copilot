package com.ama.jobhuntcopilot.dto;

import com.ama.jobhuntcopilot.entity.FitReport;
import com.ama.jobhuntcopilot.entity.JobPosting;
import java.time.Instant;

public record FitReportDetails(
        Long id,
        String title,
        String company,
        String sourceUrl,
        String judgeModel,
        Instant createdAt,
        FitReportResponse report) {
    public static FitReportDetails fromEntity(FitReport fitReport) {
        JobPosting job = fitReport.getJobPosting();

        return new FitReportDetails(
                fitReport.getId(),
                job.getTitle(),
                job.getCompany(),
                job.getSourceUrl(),
                fitReport.getJudgeModel(),
                fitReport.getCreatedAt(),
                new FitReportResponse(
                        fitReport.getVerdict(),
                        fitReport.getScore(),
                        job.getParsed().location(),
                        job.getParsed().workModel(),
                        fitReport.getRequirementMatches(),
                        fitReport.getGaps(),
                        fitReport.getHardRules(),
                        fitReport.getDealbreakers()));
    }
}
