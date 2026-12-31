package com.ama.jobhuntcopilot.entity;

import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.FitVerdict;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.dto.RuleResult;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FitReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_posting_id")
    private JobPosting jobPosting;

    @Enumerated(EnumType.STRING)
    private FitVerdict verdict;

    // null when the job has no must-haves: nothing to score
    private Double score;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<RequirementMatch> requirementMatches;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> gaps;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<RuleResult> hardRules;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> dealbreakers;

    // null when a dealbreaker stopped the check before the judge was called
    private String judgeModel;

    @CreationTimestamp
    private Instant createdAt;

    public FitReport(JobPosting jobPosting, FitReportResponse report, String judgeModel) {
        this.jobPosting = jobPosting;
        this.verdict = report.verdict();
        this.score = report.score();
        this.requirementMatches = report.requirementMatches();
        this.gaps = report.gaps();
        this.hardRules = report.hardRules();
        this.dealbreakers = report.dealbreakers();
        this.judgeModel = judgeModel;
    }
}
