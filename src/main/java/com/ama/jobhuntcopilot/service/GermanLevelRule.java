package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.Cefr;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import org.springframework.stereotype.Component;

@Component
public class GermanLevelRule implements HardRule {
    private static final String RULE = "German";

    /**
     * From this level on, German counts as required even if the posting words it softly: a company that writes
     * "fluent German" or "native German" expects it in daily work.
     */
    private static final Cefr ALWAYS_REQUIRED_FROM = Cefr.C1;

    @Override
    public RuleResult check(JobPostingResponse job, CandidatePreferences me) {
        Cefr level = job.germanLanguageLevel();
        if (level == null) {
            return new RuleResult(RULE, RuleStatus.UNKNOWN, "Not mentioned in job posting");
        }
        if (level == Cefr.NONE) {
            return new RuleResult(RULE, RuleStatus.PASS, "No German needed");
        }
        if (job.englishAccepted()) {
            return new RuleResult(RULE, RuleStatus.PASS, "German " + level + " or English accepted");
        }

        boolean required = job.germanLanguageRequired() || level.compareTo(ALWAYS_REQUIRED_FROM) >= 0;
        if (!required) {
            return new RuleResult(RULE, RuleStatus.PASS, "German " + level + " mentioned, but not required");
        }

        String reason = "Requires German " + level + ", you have " + me.germanLevel();
        return level.compareTo(me.germanLevel()) <= 0
                ? new RuleResult(RULE, RuleStatus.PASS, reason)
                : new RuleResult(RULE, RuleStatus.FAIL, reason);
    }
}
