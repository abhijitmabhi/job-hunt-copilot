package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.dto.Cefr;
import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.dto.Seniority;
import com.ama.jobhuntcopilot.dto.WorkModel;
import com.ama.jobhuntcopilot.entity.JobPosting;
import com.ama.jobhuntcopilot.exception.LlmResponseException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {
    private static final String URL = "https://jobs.example.com/123";
    private static final String FETCHED_TEXT = "Fetched: Senior Java Developer at Acme";

    private static final String FULL_JSON = """
            {"title": "Senior Java Developer", "company": "Acme GmbH", "location": "Berlin",
             "workModel": "HYBRID", "germanLanguageLevel": "B2", "germanLanguageRequired": true,
             "englishAccepted": false, "salary": 75000, "seniority": "SENIOR",
             "mustHaves": ["Java", "Spring Boot"], "niceToHaves": ["Kubernetes"]}""";

    @Mock
    private ChatModel chatModel;

    @Mock
    private JobPostFetcher jobPostFetcher;

    @Mock
    private FitReportService fitReportService;

    @Captor
    private ArgumentCaptor<Prompt> prompt;

    @Captor
    private ArgumentCaptor<JobPosting> savedJob;

    private JobService underTest;

    @BeforeEach
    void setUp() {
        underTest = new JobService(
                ChatClient.builder(chatModel).build(),
                jobPostFetcher,
                resource("You are a job posting parser."),
                resource("Job posting:\n---\n{jobPost}\n---"),
                fitReportService);
    }

    // --- choosing the input source ---

    @Test
    void shouldUseTextAndNotFetchWhenTextIsProvided() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);

        // when
        underTest.parseJobPosting(new ParseJobRequest("Senior Java Developer at Acme", null));

        // then
        verifyNoInteractions(jobPostFetcher);
        assertThat(sentUserText()).contains("Senior Java Developer at Acme");
    }

    @Test
    void shouldPreferTextOverUrlWhenBothAreProvided() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);

        // when
        underTest.parseJobPosting(new ParseJobRequest("Pasted posting", URL));

        // then
        verifyNoInteractions(jobPostFetcher);
        assertThat(sentUserText()).contains("Pasted posting").doesNotContain(FETCHED_TEXT);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " ", "\t\n  "})
    void shouldFetchFromUrlWhenTextIsNullOrBlank(String text) {
        // given
        saveReturnsPosting();
        when(jobPostFetcher.fetchText(URL)).thenReturn(FETCHED_TEXT);
        reply(FULL_JSON);

        // when
        underTest.parseJobPosting(new ParseJobRequest(text, URL));

        // then
        verify(jobPostFetcher).fetchText(URL);
        assertThat(sentUserText()).contains(FETCHED_TEXT);
    }

    @Test
    void shouldPropagateFetchFailureWithoutCallingModel() {
        // given
        when(jobPostFetcher.fetchText(URL))
                .thenThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not fetch job posting"));

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest(null, URL)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Could not fetch job posting");
        verifyNoInteractions(chatModel);
    }

    // --- reusing known postings ---

    @Test
    void shouldReturnStoredResultWithoutCallingModelWhenPostingIsKnown() {
        // given
        String text = "Senior Java Developer at Acme";
        String hash = JobPostHasher.hash(text);
        JobPostingResponse stored = new JobPostingResponse(
                "Stored Java Developer",
                "Acme GmbH",
                "Berlin",
                WorkModel.REMOTE,
                Cefr.B1,
                false,
                true,
                null,
                Seniority.SENIOR,
                List.of("Java"),
                List.of());
        when(fitReportService.findJob(hash)).thenReturn(Optional.of(new JobPosting(hash, null, text, stored)));

        // when
        JobPostingResponse result = underTest.parseJobPosting(new ParseJobRequest(text, null));

        // then
        assertThat(result).isSameAs(stored);
        verifyNoInteractions(chatModel);
        verify(fitReportService, never()).saveJob(any());
    }

    @Test
    void shouldLookUpPostingByContentHashBeforeParsing() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);
        String text = "Senior Java Developer at Acme";

        // when
        underTest.parseJobPosting(new ParseJobRequest(text, null));

        // then
        verify(fitReportService).findJob(JobPostHasher.hash(text));
        verify(chatModel).call(any(Prompt.class));
    }

    @Test
    void shouldLookUpFetchedPostingByContentNotByUrl() {
        // given
        saveReturnsPosting();
        when(jobPostFetcher.fetchText(URL)).thenReturn(FETCHED_TEXT);
        reply(FULL_JSON);

        // when
        underTest.parseJobPosting(new ParseJobRequest(null, URL));

        // then
        verify(fitReportService).findJob(JobPostHasher.hash(FETCHED_TEXT));
    }

    // --- saving new postings ---

    @Test
    void shouldSaveNewPostingWithHashTextAndParsedResult() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);
        String text = "Senior Java Developer at Acme";

        // when
        JobPostingResponse result = underTest.parseJobPosting(new ParseJobRequest(text, null));

        // then
        verify(fitReportService).saveJob(savedJob.capture());
        JobPosting saved = savedJob.getValue();
        assertThat(saved.getContentHash()).isEqualTo(JobPostHasher.hash(text));
        assertThat(saved.getSourceText()).isEqualTo(text);
        assertThat(saved.getSourceUrl()).isNull();
        assertThat(saved.getParsed()).isSameAs(result);
        assertThat(saved.getTitle()).isEqualTo("Senior Java Developer");
        assertThat(saved.getCompany()).isEqualTo("Acme GmbH");
    }

    @Test
    void shouldSaveFetchedTextAndUrlForFetchedPosting() {
        // given
        saveReturnsPosting();
        when(jobPostFetcher.fetchText(URL)).thenReturn(FETCHED_TEXT);
        reply(FULL_JSON);

        // when
        underTest.parseJobPosting(new ParseJobRequest(null, URL));

        // then
        verify(fitReportService).saveJob(savedJob.capture());
        assertThat(savedJob.getValue().getSourceText()).isEqualTo(FETCHED_TEXT);
        assertThat(savedJob.getValue().getSourceUrl()).isEqualTo(URL);
        assertThat(savedJob.getValue().getContentHash()).isEqualTo(JobPostHasher.hash(FETCHED_TEXT));
    }

    @Test
    void shouldReturnParsedResultOfSavedPosting() {
        // given
        reply(FULL_JSON);
        JobPostingResponse fromDatabase = new JobPostingResponse(
                "Saved title", null, null, null, null, false, true, null, null, List.of(), List.of());
        when(fitReportService.saveJob(any(JobPosting.class)))
                .thenAnswer(invocation -> new JobPosting("hash", null, "text", fromDatabase));

        // when
        JobPostingResponse result = underTest.parseJobPosting(new ParseJobRequest("Java role", null));

        // then
        assertThat(result).isSameAs(fromDatabase);
    }

    @Test
    void shouldNotSaveWhenModelReturnsNoEntity() {
        // given
        reply("null");

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .isInstanceOf(LlmResponseException.class);
        verify(fitReportService, never()).saveJob(any());
    }

    @Test
    void shouldNotSaveWhenModelFails() {
        // given
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("model unavailable"));

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .isInstanceOf(IllegalStateException.class);
        verify(fitReportService, never()).saveJob(any());
    }

    // --- prompt construction ---

    @Test
    void shouldSendSystemPromptAndRenderedUserPrompt() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);

        // when
        underTest.parseJobPosting(new ParseJobRequest("Java role", null));

        // then
        verify(chatModel).call(prompt.capture());
        assertThat(prompt.getValue().getSystemMessage().getText()).startsWith("You are a job posting parser.");
        assertThat(sentUserText()).startsWith("Job posting:\n---\nJava role\n---");
    }

    @Test
    void shouldPassPostingWithTemplateCharactersThroughVerbatim() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);
        String posting = "Use {braces} and <angle> brackets, $dollar and \\backslash";

        // when
        underTest.parseJobPosting(new ParseJobRequest(posting, null));

        // then
        assertThat(sentUserText()).contains(posting);
    }

    // --- mapping the model response ---

    @Test
    void shouldMapAllFieldsFromModelResponse() {
        // given
        saveReturnsPosting();
        reply(FULL_JSON);

        // when
        JobPostingResponse result = underTest.parseJobPosting(new ParseJobRequest("Java role", null));

        // then
        assertThat(result)
                .isEqualTo(new JobPostingResponse(
                        "Senior Java Developer",
                        "Acme GmbH",
                        "Berlin",
                        WorkModel.HYBRID,
                        Cefr.B2,
                        true,
                        false,
                        new BigDecimal("75000"),
                        Seniority.SENIOR,
                        List.of("Java", "Spring Boot"),
                        List.of("Kubernetes")));
    }

    @Test
    void shouldLeaveMissingNullableFieldsAsNull() {
        // given
        saveReturnsPosting();
        reply("{\"title\": \"Developer\", \"germanLanguageRequired\": false, \"englishAccepted\": true}");

        // when
        JobPostingResponse result = underTest.parseJobPosting(new ParseJobRequest("Java role", null));

        // then
        assertThat(result.title()).isEqualTo("Developer");
        assertThat(result.company()).isNull();
        assertThat(result.location()).isNull();
        assertThat(result.workModel()).isNull();
        assertThat(result.germanLanguageLevel()).isNull();
        assertThat(result.germanLanguageRequired()).isFalse();
        assertThat(result.englishAccepted()).isTrue();
        assertThat(result.salary()).isNull();
        assertThat(result.seniority()).isNull();
        assertThat(result.mustHaves()).isNull();
        assertThat(result.niceToHaves()).isNull();
    }

    // Jackson 3 fails on missing primitives by default, so the model must always send both booleans
    @Test
    void shouldFailWhenModelOmitsPrimitiveBooleanFields() {
        // given
        reply("{\"title\": \"Developer\"}");

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .hasStackTraceContaining("germanLanguageRequired");
    }

    @Test
    void shouldFailWhenModelReturnsNoEntity() {
        // given
        reply("null");

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .isInstanceOf(LlmResponseException.class)
                .hasMessage("Parser returned no result");
    }

    @Test
    void shouldFailWhenModelReturnsMalformedJson() {
        // given
        reply("this is not json");

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void shouldFailWhenModelReturnsUnknownEnumValue() {
        // given
        reply("{\"title\": \"Developer\", \"workModel\": \"SPACE\"}");

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void shouldPropagateModelFailure() {
        // given
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("model unavailable"));

        // when / then
        assertThatThrownBy(() -> underTest.parseJobPosting(new ParseJobRequest("Java role", null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("model unavailable");
    }

    @Test
    void shouldReturnEntityWhenResponseCarriesUsageMetadata() {
        // given
        saveReturnsPosting();
        ChatResponseMetadata metadata = ChatResponseMetadata.builder()
                .model("claude-test")
                .usage(new DefaultUsage(120, 45))
                .build();
        reply(new ChatResponse(List.of(new Generation(new AssistantMessage(FULL_JSON))), metadata));

        // when
        JobPostingResponse result = underTest.parseJobPosting(new ParseJobRequest("Java role", null));

        // then
        assertThat(result.title()).isEqualTo("Senior Java Developer");
    }

    // behave like the repository: saving returns the saved posting
    private void saveReturnsPosting() {
        when(fitReportService.saveJob(any(JobPosting.class))).then(returnsFirstArg());
    }

    private String sentUserText() {
        verify(chatModel).call(prompt.capture());
        return prompt.getValue().getUserMessage().getText();
    }

    private void reply(String json) {
        reply(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));
    }

    private void reply(ChatResponse response) {
        // ChatClient copies the model's default options into every request
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class))).thenReturn(response);
    }

    private static ByteArrayResource resource(String text) {
        return new ByteArrayResource(text.getBytes(StandardCharsets.UTF_8));
    }
}
