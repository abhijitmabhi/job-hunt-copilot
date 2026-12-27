package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.Judgement;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.exception.LlmResponseException;
import java.util.List;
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
public class FitJudgeService {
    private static final Logger log = LoggerFactory.getLogger(FitJudgeService.class);
    private final ChatClient judgeClient;
    private final Resource systemPrompt;
    private final Resource userPrompt;

    public FitJudgeService(
            @Qualifier("judgeClient") ChatClient judgeClient,
            @Value("classpath:prompts/fit-judge-system.st") Resource systemPrompt,
            @Value("classpath:prompts/fit-judge.st") Resource userPrompt) {
        this.judgeClient = judgeClient;
        this.systemPrompt = systemPrompt;
        this.userPrompt = userPrompt;
    }

    public List<RequirementMatch> judge(List<RequirementEvidence> evidences) {
        if (evidences.isEmpty()) {
            return List.of();
        }

        ResponseEntity<ChatResponse, Judgement> result = judgeClient
                .prompt()
                .system(systemPrompt)
                .user(u -> u.text(userPrompt).param("requirements", format(evidences)))
                .call()
                .responseEntity(Judgement.class);

        ChatResponse response = result.response();
        if (response != null) {
            ChatResponseMetadata metadata = response.getMetadata();
            log.info(
                    "fit-judge: model={}, promptTokens={}, completionTokens={}, totalTokens={}",
                    metadata.getModel(),
                    metadata.getUsage().getPromptTokens(),
                    metadata.getUsage().getCompletionTokens(),
                    metadata.getUsage().getTotalTokens());
        }

        Judgement judgement = result.entity();
        if (judgement == null) {
            throw new LlmResponseException("Judge returned no result");
        }
        List<RequirementMatch> matches = judgement.matches() == null ? List.of() : judgement.matches();
        if (matches.size() != evidences.size()) {
            log.warn("fit-judge: expected {} matches, got {}", evidences.size(), matches.size());
        }
        return matches;
    }

    static String format(List<RequirementEvidence> evidences) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < evidences.size(); i++) {
            RequirementEvidence re = evidences.get(i);
            sb.append("Requirement ")
                    .append(i + 1)
                    .append(": ")
                    .append(re.requirement())
                    .append('\n');

            List<ProfileMatch> matches = re.matches() == null ? List.of() : re.matches();
            if (matches.isEmpty()) {
                sb.append("Evidence: none\n");
            } else {
                sb.append("Evidence:\n");
                for (ProfileMatch m : matches) {
                    sb.append("- [")
                            .append(m.source())
                            .append(" / ")
                            .append(m.title())
                            .append("] ")
                            .append(oneLine(m.text()))
                            .append('\n');
                }
            }
            sb.append('\n');
        }
        return sb.toString().strip();
    }

    private static String oneLine(String text) {
        return text == null ? "" : text.strip().replaceAll("\\s*\\n\\s*", " ");
    }
}
