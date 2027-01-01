package com.ama.jobhuntcopilot.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ama.jobhuntcopilot.TestcontainersConfiguration;
import com.ama.jobhuntcopilot.dto.Cefr;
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
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

// Starts only JPA, Flyway and the datasource (no AI clients, no web layer); each test rolls back.
// replace = NONE: use the Testcontainers Postgres instead of swapping in an embedded database.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class FitReportRepositoryTest {
    private static final JobPostingResponse PARSED = new JobPostingResponse(
            "Java Developer",
            "Acme",
            "Berlin",
            WorkModel.REMOTE,
            Cefr.B2,
            true,
            false,
            new BigDecimal("75000"),
            Seniority.SENIOR,
            List.of("Java", "CSS3"),
            List.of());
    private static final List<RuleResult> RULES = List.of(new RuleResult("German", RuleStatus.PASS, "B1 is enough"));

    @Autowired
    private JobPostingRepository jobPostings;

    @Autowired
    private FitReportRepository fitReports;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldFindSavedJobByContentHash() {
        jobPostings.save(new JobPosting("hash-1", "https://jobs.example.com/1", "Java Developer at Acme", PARSED));
        flushAndClear();

        JobPosting loaded = jobPostings.findByContentHash("hash-1").orElseThrow();

        assertThat(loaded.getTitle()).isEqualTo("Java Developer");
        assertThat(loaded.getCompany()).isEqualTo("Acme");
        assertThat(loaded.getParsed()).isEqualTo(PARSED);
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(jobPostings.findByContentHash("unknown")).isEmpty();
    }

    @Test
    void shouldRejectSecondJobWithSameContentHash() {
        jobPostings.saveAndFlush(new JobPosting("hash-1", null, "text", PARSED));

        assertThatThrownBy(() -> jobPostings.saveAndFlush(new JobPosting("hash-1", null, "text", PARSED)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldSaveAndLoadAssessedReport() {
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Java", MatchStatus.MET, "Java 17", "cv.md / Experience", "Uses Java"),
                new RequirementMatch("CSS3", MatchStatus.MISSING, null, null, "No evidence"));
        FitReportResponse report = FitReportResponse.assessed(PARSED, RULES, matches, 50.0, List.of("CSS3"));

        FitReport loaded = saveAndReload(report, "claude-test");

        assertThat(loaded.getVerdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(loaded.getScore()).isEqualTo(50.0);
        assertThat(loaded.getRequirementMatches()).isEqualTo(matches);
        assertThat(loaded.getGaps()).containsExactly("CSS3");
        assertThat(loaded.getHardRules()).isEqualTo(RULES);
        assertThat(loaded.getDealbreakers()).isEmpty();
        assertThat(loaded.getJudgeModel()).isEqualTo("claude-test");
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(loaded.getJobPosting().getTitle()).isEqualTo("Java Developer");
    }

    @Test
    void shouldSaveReportWithoutScoreAndJudgeModel() {
        FitReportResponse report = FitReportResponse.assessed(PARSED, RULES, List.of(), null, List.of());

        FitReport loaded = saveAndReload(report, null);

        assertThat(loaded.getScore()).isNull();
        assertThat(loaded.getJudgeModel()).isNull();
        assertThat(loaded.getRequirementMatches()).isEmpty();
    }

    @Test
    void shouldListSummariesNewestFirstWithJobTitleAndCompany() {
        JobPosting java = jobPostings.save(new JobPosting("hash-1", null, "Java job", PARSED));
        JobPosting kotlin = jobPostings.save(new JobPosting(
                "hash-2",
                null,
                "Kotlin job",
                new JobPostingResponse(
                        "Kotlin Developer", "Beta", null, null, null, false, true, null, null, List.of(), List.of())));
        Long first = fitReports
                .save(new FitReport(
                        java, FitReportResponse.assessed(PARSED, RULES, List.of(), 80.0, List.of()), "claude-test"))
                .getId();
        Long second = fitReports
                .save(new FitReport(
                        kotlin, FitReportResponse.dealbreakers(PARSED, RULES, List.of("German: B1 < B2")), null))
                .getId();
        flushAndClear();

        List<FitReportSummary> summaries = fitReports.findSummaries();

        assertThat(summaries).extracting(FitReportSummary::id).containsExactly(second, first);
        FitReportSummary newest = summaries.getFirst();
        assertThat(newest.title()).isEqualTo("Kotlin Developer");
        assertThat(newest.company()).isEqualTo("Beta");
        assertThat(newest.verdict()).isEqualTo(FitVerdict.DEAL_BREAKER);
        assertThat(newest.score()).isZero();
        assertThat(newest.createdAt()).isNotNull();
        assertThat(summaries.getLast().title()).isEqualTo("Java Developer");
        assertThat(summaries.getLast().score()).isEqualTo(80.0);
    }

    @Test
    void shouldLoadReportWithJobPostingInOneQuery() {
        JobPosting job = jobPostings.save(new JobPosting("hash-1", "https://jobs.example.com/1", "Java job", PARSED));
        Long id = fitReports
                .save(new FitReport(
                        job, FitReportResponse.assessed(PARSED, RULES, List.of(), 80.0, List.of()), "claude-test"))
                .getId();
        flushAndClear();

        FitReport loaded = fitReports.findDetailsById(id).orElseThrow();

        assertThat(Hibernate.isInitialized(loaded.getJobPosting())).isTrue();
        assertThat(loaded.getId()).isEqualTo(id);
        assertThat(loaded.getVerdict()).isEqualTo(FitVerdict.ASSESSED);
        assertThat(loaded.getScore()).isEqualTo(80.0);
        assertThat(loaded.getJudgeModel()).isEqualTo("claude-test");
        assertThat(loaded.getJobPosting().getTitle()).isEqualTo("Java Developer");
        assertThat(loaded.getJobPosting().getSourceUrl()).isEqualTo("https://jobs.example.com/1");
    }

    @Test
    void shouldReturnEmptyForUnknownReportId() {
        assertThat(fitReports.findDetailsById(-1L)).isEmpty();
    }

    @Test
    void shouldReturnNoSummariesWhenThereAreNoReports() {
        assertThat(fitReports.findSummaries()).isEmpty();
    }

    private FitReport saveAndReload(FitReportResponse report, String judgeModel) {
        JobPosting job = jobPostings.save(new JobPosting("hash-1", null, "text", PARSED));
        Long id = fitReports.save(new FitReport(job, report, judgeModel)).getId();
        flushAndClear();
        return fitReports.findById(id).orElseThrow();
    }

    // Without clear(), Hibernate would return the same objects from memory instead of reading the database
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
