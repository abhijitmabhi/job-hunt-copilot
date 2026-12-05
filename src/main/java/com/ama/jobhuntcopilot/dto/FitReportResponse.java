package com.ama.jobhuntcopilot.dto;

import java.util.List;

public record FitReportResponse(
        FitVerdict verdict,
        Double score,
        // remove once requirementMatches are produced by LLM
        List<RequirementEvidence> requirementEvidences,
        List<RequirementMatch> requirementMatches,
        List<String> gaps,
        List<RuleResult> hardRules,
        List<String> dealbreakers) {
    public static FitReportResponse dealbreakers(List<RuleResult> checkResults, List<String> dealbreakers) {
        return new FitReportResponse(
                FitVerdict.DEAL_BREAKER, 0.0, List.of(), List.of(), List.of(), checkResults, dealbreakers);
    }

    public static FitReportResponse assessed(List<RuleResult> checkResults, List<RequirementEvidence> evidences) {
        return new FitReportResponse(
                FitVerdict.ASSESSED, 0.0, evidences, List.of(), List.of(), checkResults, List.of());
    }
}
