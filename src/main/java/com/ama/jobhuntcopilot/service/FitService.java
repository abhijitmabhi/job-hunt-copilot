package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import java.util.List;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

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
        // JobPostingResponse jobDetails = jobService.parseJobPosting(job);

        // Only for testing
        String rawData = """
                {
                  "title" : "Junior Java Developer (m/w/d)",
                  "company" : "Senacor Technologies",
                  "location" : "Berlin Metropolitan Area",
                  "workModel" : "HYBRID",
                  "germanLanguageLevel" : "B2",
                  "germanLanguageRequired" : true,
                  "salary" : null,
                  "seniority" : "JUNIOR",
                  "mustHaves" : [ "Hochschulabschluss in (Wirtschafts-)Informatik, Software Engineering oder vergleichbar", "Gutes Deutsch", "Teamfähigkeit", "Aktive Veränderungsbereitschaft" ],
                  "niceToHaves" : [ "Erste Programmiererfahrung (Java, JavaScript o. ä.)", "Leidenschaft für IT und Softwareentwicklung" ]
                }
                """;

        JobPostingResponse jobDetails = new ObjectMapper().readValue(rawData, JobPostingResponse.class);

        List<RuleResult> checkResults = hardRuleService.check(jobDetails, candidatePreferences);

        List<String> dealbreakers = checkResults.stream()
                .filter(result -> result.status() == RuleStatus.FAIL)
                .map(RuleResult::rule)
                .toList();

        if (!dealbreakers.isEmpty()) {
            return FitReportResponse.dealbreakers(checkResults, dealbreakers);
        } else {
            return new FitReportResponse(0.0, List.of(), List.of(), List.of());
        }
    }
}
