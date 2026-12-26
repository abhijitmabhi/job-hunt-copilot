package com.ama.jobhuntcopilot.dto;

import java.util.List;

public record FitReportResponse(
        FitVerdict verdict,
        Double score,
        String location,
        WorkModel workModel,
        List<RequirementMatch> requirementMatches,
        List<String> gaps,
        List<RuleResult> hardRules,
        List<String> dealbreakers) {

    public static FitReportResponse dealbreakers(
            JobPostingResponse job, List<RuleResult> checkResults, List<String> dealbreakers) {
        return new FitReportResponse(
                FitVerdict.DEAL_BREAKER,
                0.0,
                job.location(),
                job.workModel(),
                List.of(),
                List.of(),
                checkResults,
                dealbreakers);
    }

    public static FitReportResponse assessed(
            JobPostingResponse job,
            List<RuleResult> checkResults,
            List<RequirementMatch> requirementMatches,
            Double score,
            List<String> gaps) {
        return new FitReportResponse(
                FitVerdict.ASSESSED,
                score,
                job.location(),
                job.workModel(),
                requirementMatches,
                gaps,
                checkResults,
                List.of());
    }
}
