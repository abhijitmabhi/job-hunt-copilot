package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ResponseEntity;
import org.springframework.ai.chat.metadata.Usage;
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

    public JobService(
            @Qualifier("parserClient") ChatClient chatClient,
            JobPostFetcher jobPostFetcher,
            @Value("classpath:prompts/parse-job-system.st") Resource parseJobSystemPrompt,
            @Value("classpath:prompts/parse-job.st") Resource parseJobPrompt) {
        this.chatClient = chatClient;
        this.jobPostFetcher = jobPostFetcher;
        this.parseJobSystemPrompt = parseJobSystemPrompt;
        this.parseJobPrompt = parseJobPrompt;
    }

    public JobPostingResponse parseJobPosting(ParseJobRequest jobPostingText) {
        String jobPost = jobPostingText.text() != null && !jobPostingText.text().isBlank()
                ? jobPostingText.text()
                : jobPostFetcher.fetchText(jobPostingText.url());

        ResponseEntity<ChatResponse, JobPostingResponse> result = chatClient
                .prompt()
                .system(parseJobSystemPrompt)
                .user(u -> u.text(parseJobPrompt).param("jobPost", jobPost))
                .call()
                .responseEntity(JobPostingResponse.class);

        assert result.response() != null;
        Usage usage = result.response().getMetadata().getUsage();

        log.info(
                "parse-job: model={}, promptTokens={}, completionTokens={}, totalTokens={}",
                result.response().getMetadata().getModel(),
                usage.getPromptTokens(),
                usage.getCompletionTokens(),
                usage.getTotalTokens());

        return result.entity();
    }
}
