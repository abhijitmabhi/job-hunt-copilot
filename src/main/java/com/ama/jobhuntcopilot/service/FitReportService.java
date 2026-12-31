package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.entity.FitReport;
import com.ama.jobhuntcopilot.entity.JobPosting;
import com.ama.jobhuntcopilot.repository.FitReportRepository;
import com.ama.jobhuntcopilot.repository.JobPostingRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
    public FitReport saveFitReport(
            String jobText, String url, JobPostingResponse parsed, FitReportResponse report, String judgeModel) {
        // TODO: Check if a FitReport already exists for the given job posting and handle accordingly
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
