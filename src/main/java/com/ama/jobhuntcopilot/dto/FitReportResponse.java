package com.ama.jobhuntcopilot.dto;

import java.util.List;

public record FitReportResponse(
        Double score, List<RequirementMatch> requirementMatches, List<String> gaps, List<String> dealbreakers) {
    public static FitReportResponse dealbreakers(List<RuleResult> checkResults, List<String> dealbreakers) {
        return new FitReportResponse(0.0, List.of(), List.of(), dealbreakers);
    }
}
