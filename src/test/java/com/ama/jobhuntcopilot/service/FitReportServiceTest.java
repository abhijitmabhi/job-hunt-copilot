package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.dto.Cefr;
import com.ama.jobhuntcopilot.dto.FitReportDetails;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.FitReportSummary;
import com.ama.jobhuntcopilot.dto.FitVerdict;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.MatchStatus;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.dto.RuleResult;
import com.ama.jobhuntcopilot.dto.RuleStatus;
import com.ama.jobhuntcopilot.dto.Seniority;
import com.ama.jobhuntcopilot.dto.WorkModel;
import com.ama.jobhuntcopilot.entity.FitReport;
import com.ama.jobhuntcopilot.entity.JobPosting;
import com.ama.jobhuntcopilot.exception.FitReportNotFoundException;
import com.ama.jobhuntcopilot.repository.FitReportRepository;
import com.ama.jobhuntcopilot.repository.JobPostingRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FitReportServiceTest {
    private static final JobPostingResponse PARSED = new JobPostingResponse(
            "Java Developer",
            "Acme GmbH",
            "Berlin",
            WorkModel.REMOTE,
            Cefr.B2,
            true,
            false,
            null,
            Seniority.SENIOR,
            List.of("Java", "CSS3"),
            List.of());
    private static final List<RuleResult> RULES = List.of(new RuleResult("German", RuleStatus.PASS, "B1 is enough"));
    private final JobPosting job = new JobPosting("hash-1", null, "Java Developer at Acme", PARSED);

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private FitReportRepository fitReportRepository;

    @Captor
    private ArgumentCaptor<FitReport> savedReport;

    private FitReportService underTest;

    @BeforeEach
    void setUp() {
        underTest = new FitReportService(jobPostingRepository, fitReportRepository);
    }

    // --- job postings ---

    @Test
    void shouldFindJobByContentHash() {
        // given
        when(jobPostingRepository.findByContentHash("hash-1")).thenReturn(Optional.of(job));

        // when
        Optional<JobPosting> result = underTest.findJob("hash-1");

        // then
        assertThat(result).containsSame(job);
    }

    @Test
    void shouldReturnEmptyWhenJobIsUnknown() {
        // given
        when(jobPostingRepository.findByContentHash("unknown")).thenReturn(Optional.empty());

        // when
        Optional<JobPosting> result = underTest.findJob("unknown");

        // then
        assertThat(result).isEmpty();
    }

    @Test
    void shouldReturnJobReturnedByRepositoryWhenSaving() {
        // given
        // save() may return a different instance than it was given, e.g. after a merge
        JobPosting stored = new JobPosting("hash-1", null, "Java Developer at Acme", PARSED);
        when(jobPostingRepository.save(job)).thenReturn(stored);

        // when
        JobPosting result = underTest.saveJob(job);

        // then
        assertThat(result).isSameAs(stored);
        verifyNoInteractions(fitReportRepository);
    }

    // --- fit reports ---

    @Test
    void shouldSaveAssessedReportWithAllFieldsAndJudgeModel() {
        // given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Java", MatchStatus.MET, "Java 17", "cv.md / Experience", "Uses Java"),
                new RequirementMatch("CSS3", MatchStatus.MISSING, null, null, "No evidence"));
        FitReportResponse report = FitReportResponse.assessed(PARSED, RULES, matches, 50.0, List.of("CSS3"));

        // when
        underTest.saveFitReport(job, report, "judge-model");

        // then
        verify(fitReportRepository).save(savedReport.capture());
        FitReport saved = savedReport.getValue();
        assertThat(saved.getJobPosting()).isSameAs(job);
        assertThat(saved.getVerdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(saved.getScore()).isEqualTo(50.0);
        assertThat(saved.getRequirementMatches()).isEqualTo(matches);
        assertThat(saved.getGaps()).containsExactly("CSS3");
        assertThat(saved.getHardRules()).isEqualTo(RULES);
        assertThat(saved.getDealbreakers()).isEmpty();
        assertThat(saved.getJudgeModel()).isEqualTo("judge-model");
        verifyNoInteractions(jobPostingRepository);
    }

    @Test
    void shouldSaveDealbreakerReportWithoutJudgeModel() {
        // given
        FitReportResponse report = FitReportResponse.dealbreakers(PARSED, RULES, List.of("German: B1 < B2"));

        // when
        underTest.saveFitReport(job, report, null);

        // then
        verify(fitReportRepository).save(savedReport.capture());
        FitReport saved = savedReport.getValue();
        assertThat(saved.getVerdict()).isEqualTo(FitVerdict.DEAL_BREAKER);
        assertThat(saved.getScore()).isZero();
        assertThat(saved.getDealbreakers()).containsExactly("German: B1 < B2");
        assertThat(saved.getRequirementMatches()).isEmpty();
        assertThat(saved.getJudgeModel()).isNull();
    }

    @Test
    void shouldSaveReportWithoutScoreWhenNothingWasJudged() {
        // given
        FitReportResponse report = FitReportResponse.assessed(PARSED, RULES, List.of(), null, List.of());

        // when
        underTest.saveFitReport(job, report, "judge-model");

        // then
        verify(fitReportRepository).save(savedReport.capture());
        assertThat(savedReport.getValue().getScore()).isNull();
    }

    @Test
    void shouldReturnSummariesFromRepository() {
        // given
        List<FitReportSummary> summaries = List.of(
                new FitReportSummary(2L, "Kotlin Developer", "Beta", FitVerdict.DEAL_BREAKER, 0.0, Instant.now()),
                new FitReportSummary(1L, "Java Developer", "Acme GmbH", FitVerdict.ASSESSED, 80.0, Instant.now()));
        when(fitReportRepository.findSummaries()).thenReturn(summaries);

        // when
        List<FitReportSummary> result = underTest.getFitReports();

        // then
        assertThat(result).containsExactlyElementsOf(summaries);
        verifyNoInteractions(jobPostingRepository);
    }

    @Test
    void shouldMapReportAndJobPostingToDetails() {
        // given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Java", MatchStatus.MET, "Java 17", "cv.md / Experience", "Uses Java"),
                new RequirementMatch("CSS3", MatchStatus.MISSING, null, null, "No evidence"));
        FitReportResponse report = FitReportResponse.assessed(PARSED, RULES, matches, 50.0, List.of("CSS3"));
        JobPosting posting = new JobPosting("hash-1", "https://jobs.example.com/1", "Java Developer at Acme", PARSED);
        when(fitReportRepository.findDetailsById(1L))
                .thenReturn(Optional.of(new FitReport(posting, report, "judge-model")));

        // when
        FitReportDetails result = underTest.findReportById(1L);

        // then
        assertThat(result.title()).isEqualTo("Java Developer");
        assertThat(result.company()).isEqualTo("Acme GmbH");
        assertThat(result.sourceUrl()).isEqualTo("https://jobs.example.com/1");
        assertThat(result.judgeModel()).isEqualTo("judge-model");
        assertThat(result.report()).isEqualTo(report);
    }

    @Test
    void shouldKeepNullJudgeModelForDealbreakerReport() {
        // given
        FitReportResponse report = FitReportResponse.dealbreakers(PARSED, RULES, List.of("German: B1 < B2"));
        when(fitReportRepository.findDetailsById(2L)).thenReturn(Optional.of(new FitReport(job, report, null)));

        // when
        FitReportDetails result = underTest.findReportById(2L);

        // then
        assertThat(result.judgeModel()).isNull();
        assertThat(result.report()).isEqualTo(report);
    }

    @Test
    void shouldThrowFitReportNotFoundExceptionWhenFitReportIsUnknown() {
        // given
        when(fitReportRepository.findDetailsById(99L)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> underTest.findReportById(99L))
                .isInstanceOf(FitReportNotFoundException.class)
                .hasMessageContaining("Fit report not found for id: 99");
    }
}
