package com.ama.jobhuntcopilot.dto;

import java.util.List;

/**
 * Result of a fit check.
 *
 * @param location where the job is, shown as information only (no rule checks it)
 * @param workModel onsite, hybrid or remote, shown as information only
 * @param requirementEvidences raw retrieval results per requirement; temporary, remove once requirementMatches are
 *     produced by the LLM
 */
public record FitReportResponse(
        FitVerdict verdict,
        Double score,
        String location,
        WorkModel workModel,
        List<RequirementEvidence> requirementEvidences,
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
                List.of(),
                checkResults,
                dealbreakers);
    }

    public static FitReportResponse assessed(
            JobPostingResponse job, List<RuleResult> checkResults, List<RequirementEvidence> evidences) {
        return new FitReportResponse(
                FitVerdict.ASSESSED,
                0.0,
                job.location(),
                job.workModel(),
                evidences,
                List.of(),
                List.of(),
                checkResults,
                List.of());
    }
}
