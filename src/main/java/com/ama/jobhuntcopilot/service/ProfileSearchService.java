package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.SearchConfig;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.repository.ProfileChunkRepository;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class ProfileSearchService {
    private final VectorStore vectorStore;
    private final SearchConfig searchConfig;

    public ProfileSearchService(VectorStore vectorStore, SearchConfig searchConfig) {
        this.vectorStore = vectorStore;
        this.searchConfig = searchConfig;
    }

    /** Search with the configured default threshold ({@code copilot.search.min-score}). */
    public List<ProfileMatch> search(String query, int topK) {
        return search(query, topK, searchConfig.minScore());
    }

    public List<ProfileMatch> search(String query, int topK, double minScore) {
        List<Document> results = vectorStore.similaritySearch(SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(minScore)
                // only my profile; later the same table can also hold job posts
                .filterExpression("type == '%s'".formatted(ProfileChunkRepository.TYPE_PROFILE))
                .build());

        return results.stream()
                .map(ProfileSearchService::toMatch)
                .toList();
    }

    private static ProfileMatch toMatch(Document doc) {
        return new ProfileMatch(
                Objects.toString(doc.getMetadata().get("title"), null),
                Objects.toString(doc.getMetadata().get("source"), null),
                doc.getScore() == null ? 0.0 : doc.getScore(),
                doc.getText());
    }
}
