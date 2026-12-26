package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class FitService {
    private final JobService jobService;
    private final CandidatePreferences candidatePreferences;
    private final HardRuleService hardRuleService;
    private final EvidenceService evidenceService;
    private final FitJudgeService fitJudgeService;
    private final QuoteService quoteService;
    private final FitScorerService fitScorerService;

    public FitService(
            JobService jobService,
            CandidatePreferences candidatePreferences,
            HardRuleService hardRuleService,
            EvidenceService evidenceService,
            FitJudgeService fitJudgeService,
            QuoteService quoteService,
            FitScorerService fitScorerService) {
        this.jobService = jobService;
        this.candidatePreferences = candidatePreferences;
        this.hardRuleService = hardRuleService;
        this.evidenceService = evidenceService;
        this.fitJudgeService = fitJudgeService;
        this.quoteService = quoteService;
        this.fitScorerService = fitScorerService;
    }

    public FitReportResponse fitCheck(ParseJobRequest job) {
        JobPostingResponse jobDetails = jobService.parseJobPosting(job);

        List<RuleResult> checkResults = hardRuleService.check(jobDetails, candidatePreferences);

        List<String> dealbreakers = checkResults.stream()
                .filter(result -> result.status() == RuleStatus.FAIL)
                .map(s -> s.rule() + ": " + s.reason())
                .toList();

        if (!dealbreakers.isEmpty()) {
            return FitReportResponse.dealbreakers(jobDetails, checkResults, dealbreakers);
        }

        List<String> mustHaves = jobDetails.mustHaves() == null ? List.of() : jobDetails.mustHaves();
        List<RequirementEvidence> evidences = evidenceService.findEvidenceForRequirements(mustHaves, 3);

        List<RequirementMatch> judged = fitJudgeService.judge(evidences);

        List<RequirementMatch> verified = quoteService.verify(judged, evidences);

        Double score = fitScorerService.score(verified);
        List<String> gaps = fitScorerService.gaps(verified);

        return FitReportResponse.assessed(jobDetails, checkResults, verified, score, gaps);
    }
}
