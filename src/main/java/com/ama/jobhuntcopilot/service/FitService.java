package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.config.ModelConfig;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import com.ama.jobhuntcopilot.entity.JobPosting;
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
    private final FitReportService fitReportService;
    private final ModelConfig modelConfig;

    public FitService(
            JobService jobService,
            CandidatePreferences candidatePreferences,
            HardRuleService hardRuleService,
            EvidenceService evidenceService,
            FitJudgeService fitJudgeService,
            QuoteService quoteService,
            FitScorerService fitScorerService,
            FitReportService fitReportService,
            ModelConfig modelConfig) {
        this.jobService = jobService;
        this.candidatePreferences = candidatePreferences;
        this.hardRuleService = hardRuleService;
        this.evidenceService = evidenceService;
        this.fitJudgeService = fitJudgeService;
        this.quoteService = quoteService;
        this.fitScorerService = fitScorerService;
        this.fitReportService = fitReportService;
        this.modelConfig = modelConfig;
    }

    public FitReportResponse fitCheck(ParseJobRequest job) {
        JobPosting posting = jobService.findOrParse(job);
        JobPostingResponse jobDetails = posting.getParsed();

        List<RuleResult> checkResults = hardRuleService.check(jobDetails, candidatePreferences);

        List<String> dealbreakers = checkResults.stream()
                .filter(result -> result.status() == RuleStatus.FAIL)
                .map(s -> s.rule() + ": " + s.reason())
                .toList();

        if (!dealbreakers.isEmpty()) {
            FitReportResponse report = FitReportResponse.dealbreakers(jobDetails, checkResults, dealbreakers);
            fitReportService.saveFitReport(posting, report, null);

            return report;
        }

        List<String> mustHaves = jobDetails.mustHaves() == null ? List.of() : jobDetails.mustHaves();
        List<RequirementEvidence> evidences = evidenceService.findEvidenceForRequirements(mustHaves, 3);

        List<RequirementMatch> judged = fitJudgeService.judge(evidences);

        List<RequirementMatch> verified = quoteService.verify(judged, evidences);

        Double score = fitScorerService.score(verified);
        List<String> gaps = fitScorerService.gaps(verified);

        FitReportResponse report = FitReportResponse.assessed(jobDetails, checkResults, verified, score, gaps);
        fitReportService.saveFitReport(posting, report, modelConfig.judge());

        return report;
    }
}
