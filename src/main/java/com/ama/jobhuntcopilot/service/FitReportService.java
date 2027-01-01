package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.FitReportDetails;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.FitReportSummary;
import com.ama.jobhuntcopilot.entity.FitReport;
import com.ama.jobhuntcopilot.entity.JobPosting;
import com.ama.jobhuntcopilot.exception.FitReportNotFoundException;
import com.ama.jobhuntcopilot.repository.FitReportRepository;
import com.ama.jobhuntcopilot.repository.JobPostingRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class FitReportService {
    private final JobPostingRepository jobPostingRepository;
    private final FitReportRepository fitReportRepository;

    public FitReportService(JobPostingRepository jobPostingRepository, FitReportRepository fitReportRepository) {
        this.jobPostingRepository = jobPostingRepository;
        this.fitReportRepository = fitReportRepository;
    }

    public Optional<JobPosting> findJob(String contentHash) {
        return jobPostingRepository.findByContentHash(contentHash);
    }

    public JobPosting saveJob(JobPosting job) {
        return this.jobPostingRepository.save(job);
    }

    public void saveFitReport(JobPosting job, FitReportResponse report, String judgeModel) {
        this.fitReportRepository.save(new FitReport(job, report, judgeModel));
    }

    public List<FitReportSummary> getFitReports() {
        return fitReportRepository.findSummaries();
    }

    public FitReportDetails findReportById(Long id) {
        return fitReportRepository
                .findDetailsById(id)
                .map(FitReportDetails::fromEntity)
                .orElseThrow(() -> new FitReportNotFoundException("Fit report not found for id: " + id));
    }
}
