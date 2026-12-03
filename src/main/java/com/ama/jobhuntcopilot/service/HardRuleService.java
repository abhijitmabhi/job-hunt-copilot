package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.RuleResult;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class HardRuleService {
    private final List<HardRule> rules;

    public HardRuleService(List<HardRule> rules) {
        this.rules = rules;
    }

    public List<RuleResult> check(JobPostingResponse job, CandidatePreferences me) {
        return rules.stream().map(rule -> rule.check(job, me)).toList();
    }
}
