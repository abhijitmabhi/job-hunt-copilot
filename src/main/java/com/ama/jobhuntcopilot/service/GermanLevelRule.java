package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import org.springframework.stereotype.Component;

@Component
public class GermanLevelRule implements HardRule {

    @Override
    public RuleResult check(JobPostingResponse job, CandidatePreferences me) {
        if (job.germanLanguageLevel() == null) {
            return new RuleResult("German", RuleStatus.UNKNOWN, "Not mentioned in job posting");
        }

        if (!job.germanLanguageRequired() || job.germanLanguageLevel().compareTo(me.germanLevel()) <= 0) {
            return new RuleResult("German", RuleStatus.PASS, "Job posting meets candidate's German level");
        }

        return new RuleResult(
                "German",
                RuleStatus.FAIL,
                "Required German level is " + job.germanLanguageLevel() + ", candidate's level is " + me.germanLevel());
    }
}
