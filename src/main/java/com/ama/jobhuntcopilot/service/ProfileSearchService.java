package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.SearchConfig;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.repository.ProfileChunkRepository;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

@Service
public class ProfileSearchService {
    private final VectorStore vectorStore;
    private final SearchConfig searchConfig;

    public ProfileSearchService(VectorStore vectorStore, SearchConfig searchConfig) {
        this.vectorStore = vectorStore;
        this.searchConfig = searchConfig;
    }

    public static final String PREFERENCES_SOURCE = "preferences.md";

    private static final String PROFILE_FILTER = "type == '%s'".formatted(ProfileChunkRepository.TYPE_PROFILE);
    private static final String EVIDENCE_FILTER = PROFILE_FILTER + " && source != '%s'".formatted(PREFERENCES_SOURCE);

    public List<ProfileMatch> search(String query, int topK) {
        return search(query, topK, searchConfig.minScore());
    }

    public List<ProfileMatch> search(String query, int topK, double minScore) {
        return search(query, topK, minScore, PROFILE_FILTER);
    }

    public List<ProfileMatch> searchEvidence(String query, int topK) {
        return search(query, topK, searchConfig.minScore(), EVIDENCE_FILTER);
    }

    private List<ProfileMatch> search(String query, int topK, double minScore, String filter) {
        List<Document> results = vectorStore.similaritySearch(SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(minScore)
                .filterExpression(filter)
                .build());

        return results.stream().map(ProfileSearchService::toMatch).toList();
    }

    private static ProfileMatch toMatch(Document doc) {
        return new ProfileMatch(
                Objects.toString(doc.getMetadata().get("title"), null),
                Objects.toString(doc.getMetadata().get("source"), null),
                doc.getScore() == null ? 0.0 : doc.getScore(),
                doc.getText());
    }
}
