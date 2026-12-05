package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.config.SearchConfig;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

@ExtendWith(MockitoExtension.class)
class ProfileSearchServiceTest {
    @Mock
    private VectorStore vectorStore;

    @Captor
    private ArgumentCaptor<SearchRequest> request;

    private ProfileSearchService underTest;

    @BeforeEach
    void setUp() {
        underTest = new ProfileSearchService(vectorStore, new SearchConfig(0.55));
        when(vectorStore.similaritySearch(any(SearchRequest.class))).thenReturn(List.of());
    }

    @Test
    void evidenceSearchShouldLeaveOutPreferences() {
        underTest.searchEvidence("teamwork", 3);

        verify(vectorStore).similaritySearch(request.capture());
        assertThat(request.getValue().getFilterExpression())
                .hasToString(filterFor("type == 'profile' && source != 'preferences.md'"));
        assertThat(request.getValue().getTopK()).isEqualTo(3);
        assertThat(request.getValue().getSimilarityThreshold()).isEqualTo(0.55);
    }

    @Test
    void normalSearchShouldIncludePreferences() {
        underTest.search("teamwork", 5);

        verify(vectorStore).similaritySearch(request.capture());
        assertThat(request.getValue().getFilterExpression()).hasToString(filterFor("type == 'profile'"));
    }

    private static String filterFor(String expression) {
        return SearchRequest.builder()
                .filterExpression(expression)
                .build()
                .getFilterExpression()
                .toString();
    }
}
