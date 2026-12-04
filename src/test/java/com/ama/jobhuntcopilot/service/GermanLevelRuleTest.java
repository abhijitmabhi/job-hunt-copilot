package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.Cefr;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import com.ama.jobhuntcopilot.dto.WorkModel;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GermanLevelRuleTest {

    private final GermanLevelRule rule = new GermanLevelRule();

    @Test
    void shouldFailWhenRequiredLevelIsAboveCandidateLevel() {
        RuleResult result = rule.check(job(Cefr.B2, true), candidate(Cefr.B1));

        assertThat(result.status()).isEqualTo(RuleStatus.FAIL);
        assertThat(result.reason()).contains("B2").contains("B1");
    }

    @Test
    void shouldPassWhenRequiredLevelEqualsCandidateLevel() {
        RuleResult result = rule.check(job(Cefr.B1, true), candidate(Cefr.B1));

        assertThat(result.status()).isEqualTo(RuleStatus.PASS);
    }

    @Test
    void shouldPassWhenGermanIsNotRequiredEvenIfLevelIsHigh() {
        RuleResult result = rule.check(job(Cefr.C1, false), candidate(Cefr.B1));

        assertThat(result.status()).isEqualTo(RuleStatus.PASS);
    }

    @Test
    void shouldPassWhenJobNeedsNoGerman() {
        RuleResult result = rule.check(job(Cefr.NONE, true), candidate(Cefr.B1));

        assertThat(result.status()).isEqualTo(RuleStatus.PASS);
    }

    @Test
    void shouldBeUnknownWhenLevelIsMissing() {
        RuleResult result = rule.check(job(null, true), candidate(Cefr.B1));

        assertThat(result.status()).isEqualTo(RuleStatus.UNKNOWN);
    }

    @ParameterizedTest(name = "job requires {0}, candidate has {1} -> {2}")
    @CsvSource({
        "A2, B1, PASS",
        "B1, B1, PASS",
        "B2, B1, FAIL",
        "C1, B1, FAIL",
        "C2, C1, FAIL",
        "C1, C2, PASS",
        "NATIVE, C2, FAIL",
        "C2, NATIVE, PASS"
    })
    void shouldCompareLevelsInCefrOrder(Cefr required, Cefr candidateLevel, RuleStatus expected) {
        RuleResult result = rule.check(job(required, true), candidate(candidateLevel));

        assertThat(result.status()).isEqualTo(expected);
    }

    private static JobPostingResponse job(Cefr germanLevel, boolean germanRequired) {
        return new JobPostingResponse(
                "Java Developer",
                "Company",
                "Berlin",
                WorkModel.HYBRID,
                germanLevel,
                germanRequired,
                null,
                null,
                List.of(),
                List.of());
    }

    private static CandidatePreferences candidate(Cefr germanLevel) {
        return new CandidatePreferences(germanLevel, Set.of(WorkModel.HYBRID), null);
    }
}
