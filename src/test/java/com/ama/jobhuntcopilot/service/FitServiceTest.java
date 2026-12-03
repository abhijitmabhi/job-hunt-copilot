package com.ama.jobhuntcopilot.service;

import static com.ama.jobhuntcopilot.dto.Cefr.B1;
import static com.ama.jobhuntcopilot.dto.Cefr.B2;
import static com.ama.jobhuntcopilot.dto.Seniority.JUNIOR;
import static com.ama.jobhuntcopilot.dto.WorkModel.HYBRID;
import static com.ama.jobhuntcopilot.dto.WorkModel.ONSITE;
import static com.ama.jobhuntcopilot.dto.WorkModel.REMOTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FitServiceTest {
    @Mock
    HardRuleService hardRuleService;

    @Mock
    private JobService jobService;

    private final CandidatePreferences candidatePreferences = new CandidatePreferences(
            B1,
            List.of("Berlin", "Hamburg", "Munich"),
            Set.of(REMOTE, HYBRID, ONSITE),
            true,
            BigDecimal.valueOf(60000));

    private final ParseJobRequest jobRequest = new ParseJobRequest("Some job posting text", null);
    private final JobPostingResponse jobPostingResponse = new JobPostingResponse(
            "Software Engineer",
            "Tech Company",
            "Berlin",
            REMOTE,
            B2,
            true,
            null,
            JUNIOR,
            List.of("Java", "Spring"),
            List.of("Docker", "Kubernetes"));

    private FitService underTest;

    @BeforeEach
    void setUp() {
        underTest = new FitService(jobService, candidatePreferences, hardRuleService);
    }

    @Test
    void shouldNotPassCheckWhenCandidatePreferencesAreNotMet() {
        // given
        when(jobService.parseJobPosting(jobRequest)).thenReturn(jobPostingResponse);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(
                        new RuleResult(
                                "german-language-level",
                                RuleStatus.FAIL,
                                "Candidate's German level is B1, but the job requires B2"),
                        new RuleResult("location", RuleStatus.PASS, "Candidate is willing to relocate"),
                        new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work"),
                        new RuleResult("salary-floor", RuleStatus.PASS, "Candidate's salary expectation is met")));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.dealbreakers()).size().isGreaterThan(0);
        assertThat(result.dealbreakers())
                .contains("german-language-level: Candidate's German level is B1, but the job requires B2");
    }

    @Test
    void shouldReturnNoDealbreakersWhenAllRulesPass() {
        // given
        when(jobService.parseJobPosting(jobRequest)).thenReturn(jobPostingResponse);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(
                        new RuleResult("german-language-level", RuleStatus.PASS, "Level is sufficient"),
                        new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work")));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.dealbreakers()).isEmpty();
    }

    @Test
    void shouldListEveryFailedRuleInOrder() {
        // given
        when(jobService.parseJobPosting(jobRequest)).thenReturn(jobPostingResponse);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(
                        new RuleResult("german-language-level", RuleStatus.FAIL, "B1 < B2"),
                        new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work"),
                        new RuleResult("city", RuleStatus.FAIL, "Stuttgart is not a preferred city")));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.dealbreakers())
                .containsExactly("german-language-level: B1 < B2", "city: Stuttgart is not a preferred city");
    }

    @Test
    void shouldNotTreatUnknownRuleAsDealbreaker() {
        // given
        when(jobService.parseJobPosting(jobRequest)).thenReturn(jobPostingResponse);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(
                        new RuleResult("german-language-level", RuleStatus.UNKNOWN, "Posting does not mention German"),
                        new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work")));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.dealbreakers()).isEmpty();
    }

    @Test
    void shouldReturnNoDealbreakersWhenNoRulesAreRegistered() {
        // given
        when(jobService.parseJobPosting(jobRequest)).thenReturn(jobPostingResponse);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(List.of());

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.dealbreakers()).isEmpty();
    }

    @Test
    void shouldNotRunRulesWhenParsingFails() {
        // given
        when(jobService.parseJobPosting(jobRequest)).thenThrow(new IllegalStateException("LLM unavailable"));

        // when / then
        assertThatThrownBy(() -> underTest.fitCheck(jobRequest))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("LLM unavailable");
        verify(hardRuleService, never()).check(any(), any());
    }
}
