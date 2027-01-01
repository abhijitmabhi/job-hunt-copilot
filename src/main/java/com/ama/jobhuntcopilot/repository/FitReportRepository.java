package com.ama.jobhuntcopilot.repository;

import com.ama.jobhuntcopilot.dto.FitReportSummary;
import com.ama.jobhuntcopilot.entity.FitReport;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FitReportRepository extends JpaRepository<FitReport, Long> {

    @Query("""
            select new com.ama.jobhuntcopilot.dto.FitReportSummary(
                r.id, j.title, j.company, r.verdict, r.score, r.createdAt)
            from FitReport r
            join r.jobPosting j
            order by r.createdAt desc, r.id desc
            """)
    List<FitReportSummary> findSummaries();

    @Query("""
            select new com.ama.jobhuntcopilot.dto.FitReportSummary(
                r.id, j.title, j.company, r.verdict, r.score, r.createdAt)
            from FitReport r
            join r.jobPosting j
            where r.id = :id
            """)
    Optional<FitReportSummary> findSummaryById(@Param("id") Long id);
}
