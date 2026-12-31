package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.entity.JobPosting;
import com.ama.jobhuntcopilot.exception.LlmResponseException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

@Service
public class JobService {
    private static final Logger log = LoggerFactory.getLogger(JobService.class);
    private final ChatClient chatClient;
    private final JobPostFetcher jobPostFetcher;
    private final Resource parseJobSystemPrompt;
    private final Resource parseJobPrompt;
    private final FitReportService fitReportService;

    public JobService(
            @Qualifier("parserClient") ChatClient chatClient,
            JobPostFetcher jobPostFetcher,
            @Value("classpath:prompts/parse-job-system.st") Resource parseJobSystemPrompt,
            @Value("classpath:prompts/parse-job.st") Resource parseJobPrompt,
            FitReportService fitReportService) {
        this.chatClient = chatClient;
        this.jobPostFetcher = jobPostFetcher;
        this.parseJobSystemPrompt = parseJobSystemPrompt;
        this.parseJobPrompt = parseJobPrompt;
        this.fitReportService = fitReportService;
    }

    public JobPostingResponse parseJobPosting(ParseJobRequest request) {
        String jobPost = loadText(request);
        String contentHash = JobPostHasher.hash(jobPost);
        Optional<JobPosting> existingJobPost = fitReportService.findJob(contentHash);

        if (existingJobPost.isPresent()) {
            log.info("Found existing job posting with content hash");
            return existingJobPost.get().getParsed();
        } else {
            log.info("No existing job posting found with content hash");
            return parse(jobPost);
        }
    }

    public String loadText(ParseJobRequest request) {
        return request.text() != null && !request.text().isBlank()
                ? request.text()
                : jobPostFetcher.fetchText(request.url());
    }

    public JobPostingResponse parse(String jobPost) {
        ResponseEntity<ChatResponse, JobPostingResponse> result = chatClient
                .prompt()
                .system(parseJobSystemPrompt)
                .user(u -> u.text(parseJobPrompt).param("jobPost", jobPost))
                .call()
                .responseEntity(JobPostingResponse.class);

        ChatResponse response = result.response();

        if (response != null) {
            ChatResponseMetadata metadata = response.getMetadata();
            log.info(
                    "parse-job: model={}, promptTokens={}, completionTokens={}, totalTokens={}",
                    metadata.getModel(),
                    metadata.getUsage().getPromptTokens(),
                    metadata.getUsage().getCompletionTokens(),
                    metadata.getUsage().getTotalTokens());
        }

        JobPostingResponse job = result.entity();

        if (job == null) {
            throw new LlmResponseException("Parser returned no result");
        }

        return job;
    }
}
