package com.ama.jobhuntcopilot.repository;

import com.ama.jobhuntcopilot.entity.JobPosting;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobPostingRepository extends JpaRepository<JobPosting, Long> {
    Optional<JobPosting> findByContentHash(String contentHash);
}
