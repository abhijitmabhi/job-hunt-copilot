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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.config.CandidatePreferences;
import com.ama.jobhuntcopilot.config.ModelConfig;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.FitVerdict;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.MatchStatus;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import com.ama.jobhuntcopilot.entity.JobPosting;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FitServiceTest {
    private final CandidatePreferences candidatePreferences =
            new CandidatePreferences(B1, Set.of(REMOTE, HYBRID, ONSITE), BigDecimal.valueOf(60000));
    private final ParseJobRequest jobRequest = new ParseJobRequest("Some job posting text", null);
    private final JobPostingResponse jobPostingResponse = new JobPostingResponse(
            "Software Engineer",
            "Tech Company",
            "Berlin",
            REMOTE,
            B2,
            true,
            false,
            null,
            JUNIOR,
            List.of("Java", "Spring"),
            List.of("Docker", "Kubernetes"));
    private final JobPosting posting = posting(jobPostingResponse);
    private final ModelConfig modelConfig = new ModelConfig("parser-model", "judge-model");

    @Mock
    HardRuleService hardRuleService;

    @Mock
    private JobService jobService;

    @Mock
    private EvidenceService evidenceService;

    @Mock
    private FitJudgeService fitJudgeService;

    @Mock
    private QuoteService quoteService;

    @Mock
    private FitScorerService fitScorerService;

    @Mock
    private FitReportService fitReportService;

    @Captor
    private ArgumentCaptor<FitReportResponse> savedReport;

    private FitService underTest;

    @BeforeEach
    void setUp() {
        underTest = new FitService(
                jobService,
                candidatePreferences,
                hardRuleService,
                evidenceService,
                fitJudgeService,
                quoteService,
                fitScorerService,
                fitReportService,
                modelConfig);
    }

    @Test
    void shouldNotPassCheckWhenCandidatePreferencesAreNotMet() {
        // given
        List<RuleResult> ruleResults = List.of(
                new RuleResult(
                        "german-language-level",
                        RuleStatus.FAIL,
                        "Candidate's German level is B1, but the job requires B2"),
                new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work"),
                new RuleResult("salary-floor", RuleStatus.PASS, "Candidate's salary expectation is met"));

        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(ruleResults);

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.verdict()).isEqualTo(FitVerdict.DEAL_BREAKER);
        assertThat(result.score()).isZero();
        // location is shown even when a rule fails
        assertThat(result.location()).isEqualTo("Berlin");
        assertThat(result.dealbreakers())
                .containsExactly("german-language-level: Candidate's German level is B1, but the job requires B2");
        assertThat(result.hardRules()).containsExactlyElementsOf(ruleResults);
        assertThat(result.requirementMatches()).isEmpty();
        assertThat(result.gaps()).isEmpty();
        verifyNoInteractions(evidenceService, fitJudgeService, quoteService, fitScorerService);
    }

    @Test
    void shouldReturnNoDealbreakersWhenAllRulesPass() {
        // given
        List<RuleResult> ruleResults = List.of(
                new RuleResult("german-language-level", RuleStatus.PASS, "Level is sufficient"),
                new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work"));
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(ruleResults);

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.verdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(result.dealbreakers()).isEmpty();
        assertThat(result.hardRules()).containsExactlyElementsOf(ruleResults);
    }

    @Test
    void shouldReturnEvidenceForMustHavesWhenNoDealbreakers() {
        // given
        List<RequirementEvidence> evidences = List.of(
                new RequirementEvidence(
                        "Java",
                        List.of(
                                new ProfileMatch("Experience", "cv.md", 0.9, "5 years Java 17"),
                                new ProfileMatch("Experience", "skills.md", 0.8, "JavaScript, React"))),
                new RequirementEvidence("Spring", List.of()));
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Java", MatchStatus.MET, "5 years Java 17", "cv.md", "Profile shows Java 17"),
                new RequirementMatch("Spring", MatchStatus.MISSING, null, null, "No Spring experience found"));
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work")));
        when(evidenceService.findEvidenceForRequirements(List.of("Java", "Spring"), 3))
                .thenReturn(evidences);
        when(fitJudgeService.judge(evidences)).thenReturn(matches);
        when(quoteService.verify(matches, evidences)).thenReturn(matches);
        when(fitScorerService.score(matches)).thenReturn(50.0);
        when(fitScorerService.gaps(matches)).thenReturn(List.of("Spring"));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.verdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(result.requirementMatches()).containsExactlyElementsOf(matches);
        assertThat(result.location()).isEqualTo("Berlin");
        assertThat(result.gaps()).containsExactly("Spring");
        assertThat(result.workModel()).isEqualTo(REMOTE);
        assertThat(result.score()).isEqualTo(50.0);
    }

    @Test
    void shouldSearchEvidenceWithEmptyListWhenJobHasNoMustHaves() {
        // given
        JobPostingResponse jobWithoutMustHaves = new JobPostingResponse(
                "Software Engineer", "Tech Company", "Berlin", REMOTE, B2, true, false, null, JUNIOR, null, List.of());
        when(jobService.findOrParse(jobRequest)).thenReturn(posting(jobWithoutMustHaves));
        when(hardRuleService.check(jobWithoutMustHaves, candidatePreferences)).thenReturn(List.of());
        when(fitScorerService.score(List.of())).thenReturn(null);
        when(fitScorerService.gaps(List.of())).thenReturn(List.of());

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        verify(evidenceService).findEvidenceForRequirements(List.of(), 3);
        assertThat(result.verdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(result.requirementMatches()).isEmpty();
        // nothing to judge: no score, rather than a score of 0
        assertThat(result.score()).isNull();
        assertThat(result.gaps()).isEmpty();
    }

    @Test
    void shouldListEveryFailedRuleInOrder() {
        // given
        List<RuleResult> ruleResults = List.of(
                new RuleResult("german-language-level", RuleStatus.FAIL, "B1 < B2"),
                new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work"),
                new RuleResult("salary-floor", RuleStatus.FAIL, "50000 is below 60000"));
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(ruleResults);

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.verdict()).isEqualTo(FitVerdict.DEAL_BREAKER);
        assertThat(result.dealbreakers())
                .containsExactly("german-language-level: B1 < B2", "salary-floor: 50000 is below 60000");
        assertThat(result.hardRules()).containsExactlyElementsOf(ruleResults);
    }

    @Test
    void shouldNotTreatUnknownRuleAsDealbreaker() {
        // given
        RuleResult unknown =
                new RuleResult("german-language-level", RuleStatus.UNKNOWN, "Posting does not mention German");
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(
                        unknown, new RuleResult("work-model", RuleStatus.PASS, "Candidate accepts remote work")));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.verdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(result.dealbreakers()).isEmpty();
        assertThat(result.hardRules()).contains(unknown);
    }

    @Test
    void shouldReturnNoDealbreakersWhenNoRulesAreRegistered() {
        // given
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(List.of());

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.verdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(result.dealbreakers()).isEmpty();
        assertThat(result.hardRules()).isEmpty();
    }

    @Test
    void shouldNotRunRulesWhenParsingFails() {
        // given
        when(jobService.findOrParse(jobRequest)).thenThrow(new IllegalStateException("LLM unavailable"));

        // when / then
        assertThatThrownBy(() -> underTest.fitCheck(jobRequest))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("LLM unavailable");
        verify(hardRuleService, never()).check(any(), any());
        verifyNoInteractions(evidenceService, fitJudgeService, quoteService, fitScorerService, fitReportService);
    }

    @Test
    void shouldScoreAndFindGapsOnVerifiedMatchesNotJudgedMatches() {
        // given
        List<RequirementEvidence> evidences = List.of(
                new RequirementEvidence(
                        "Java",
                        List.of(
                                new ProfileMatch("Experience", "cv.md", 0.9, "Java 17, Spring Boot"),
                                new ProfileMatch("Experience", "skills.md", 0.8, "JavaScript, React"))),
                new RequirementEvidence("Spring", List.of()));
        // the judge claims MET for both, but neither quote is in the profile
        List<RequirementMatch> judged = List.of(
                new RequirementMatch("Java", MatchStatus.MET, "Senior Java Developer", "cv.md", "Profile shows Java"),
                new RequirementMatch("Spring", MatchStatus.PARTIAL, "Spring Cloud", "cv.md", "Some Spring"));
        List<RequirementMatch> verified = List.of(
                new RequirementMatch(
                        "Java", MatchStatus.PARTIAL, "Senior Java Developer", "cv.md", "Quote not found in profile"),
                new RequirementMatch("Spring", MatchStatus.MISSING, null, null, "Quote not found in profile"));

        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(List.of());
        when(evidenceService.findEvidenceForRequirements(List.of("Java", "Spring"), 3))
                .thenReturn(evidences);
        when(fitJudgeService.judge(evidences)).thenReturn(judged);
        when(quoteService.verify(judged, evidences)).thenReturn(verified);
        when(fitScorerService.score(verified)).thenReturn(25.0);
        when(fitScorerService.gaps(verified)).thenReturn(List.of("Spring"));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        assertThat(result.requirementMatches()).containsExactlyElementsOf(verified);
        assertThat(result.score()).isEqualTo(25.0);
        assertThat(result.gaps()).containsExactly("Spring");
        verify(fitScorerService, never()).score(judged);
        verify(fitScorerService, never()).gaps(judged);
    }

    // --- saving the report ---

    @Test
    void shouldSaveDealbreakerReportWithoutJudgeModel() {
        // given
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences))
                .thenReturn(List.of(new RuleResult("german-language-level", RuleStatus.FAIL, "B1 < B2")));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        // the judge never ran, so there is no judge model to record
        verify(fitReportService).saveFitReport(same(posting), savedReport.capture(), isNull());
        assertThat(savedReport.getValue()).isSameAs(result);
    }

    @Test
    void shouldSaveAssessedReportWithJudgeModel() {
        // given
        List<RequirementEvidence> evidences = List.of(new RequirementEvidence("Java", List.of()));
        List<RequirementMatch> matches =
                List.of(new RequirementMatch("Java", MatchStatus.MISSING, null, null, "No Java found"));
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(List.of());
        when(evidenceService.findEvidenceForRequirements(List.of("Java", "Spring"), 3))
                .thenReturn(evidences);
        when(fitJudgeService.judge(evidences)).thenReturn(matches);
        when(quoteService.verify(matches, evidences)).thenReturn(matches);
        when(fitScorerService.score(matches)).thenReturn(0.0);
        when(fitScorerService.gaps(matches)).thenReturn(List.of("Java"));

        // when
        FitReportResponse result = underTest.fitCheck(jobRequest);

        // then
        verify(fitReportService).saveFitReport(same(posting), savedReport.capture(), eq("judge-model"));
        assertThat(savedReport.getValue()).isSameAs(result);
    }

    @Test
    void shouldNotSaveReportWhenJudgeFails() {
        // given
        when(jobService.findOrParse(jobRequest)).thenReturn(posting);
        when(hardRuleService.check(jobPostingResponse, candidatePreferences)).thenReturn(List.of());
        when(evidenceService.findEvidenceForRequirements(List.of("Java", "Spring"), 3))
                .thenReturn(List.of());
        when(fitJudgeService.judge(List.of())).thenThrow(new IllegalStateException("judge unavailable"));

        // when / then
        assertThatThrownBy(() -> underTest.fitCheck(jobRequest)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(fitReportService);
    }

    private static JobPosting posting(JobPostingResponse parsed) {
        return new JobPosting("hash", null, "Some job posting text", parsed);
    }
}
