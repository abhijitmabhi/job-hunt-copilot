package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import org.springframework.stereotype.Component;

@Component
public class CityRule implements HardRule {
    @Override
    public RuleResult check(JobPostingResponse job, CandidatePreferences me) {
        if (!me.cities().contains(job.location())) {
            return new RuleResult(
                    "CityRule",
                    RuleStatus.FAIL,
                    "Job location " + job.location() + " is not in candidate's preferred cities: " + me.cities());
        }

        return new RuleResult(
                "CityRule",
                RuleStatus.PASS,
                "Job location " + job.location() + " is in candidate's preferred cities: " + me.cities());
    }
}
