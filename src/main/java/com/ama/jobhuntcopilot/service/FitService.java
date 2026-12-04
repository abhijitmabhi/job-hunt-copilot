package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.FitVerdict;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class FitService {
    private final JobService jobService;
    private final CandidatePreferences candidatePreferences;
    private final HardRuleService hardRuleService;

    public FitService(
            JobService jobService, CandidatePreferences candidatePreferences, HardRuleService hardRuleService) {
        this.jobService = jobService;
        this.candidatePreferences = candidatePreferences;
        this.hardRuleService = hardRuleService;
    }

    public FitReportResponse fitCheck(ParseJobRequest job) {
        JobPostingResponse jobDetails = jobService.parseJobPosting(job);

        List<RuleResult> checkResults = hardRuleService.check(jobDetails, candidatePreferences);

        List<String> dealbreakers = checkResults.stream()
                .filter(result -> result.status() == RuleStatus.FAIL)
                .map(s -> s.rule() + ": " + s.reason())
                .toList();

        if (!dealbreakers.isEmpty()) {
            return FitReportResponse.dealbreakers(checkResults, dealbreakers);
        } else {
            return new FitReportResponse(FitVerdict.ASSESSED, 0.0, List.of(), List.of(), checkResults, List.of());
        }
    }
}
