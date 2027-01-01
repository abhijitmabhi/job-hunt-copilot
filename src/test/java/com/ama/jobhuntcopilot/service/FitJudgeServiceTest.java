package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.dto.MatchStatus;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import com.ama.jobhuntcopilot.exception.LlmResponseException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.core.io.ByteArrayResource;

@ExtendWith(MockitoExtension.class)
class FitJudgeServiceTest {
    @Mock
    private ChatModel chatModel;

    @Captor
    private ArgumentCaptor<Prompt> prompt;

    private FitJudgeService underTest;

    private final List<RequirementEvidence> evidences = List.of(
            new RequirementEvidence(
                    "TDD", List.of(new ProfileMatch("Testing", "skills.md", 0.652, "JUnit 5,\n  Mockito,\nTDD"))),
            new RequirementEvidence("CSS3", List.of()));

    @BeforeEach
    void setUp() {
        underTest = new FitJudgeService(
                ChatClient.builder(chatModel).build(),
                resource("You are a judge."),
                resource("Judge each requirement.\n\n{requirements}"));
    }

    @Test
    void shouldNotCallModelWhenThereAreNoRequirements() {
        List<RequirementMatch> result = underTest.judge(List.of());

        assertThat(result).isEmpty();
        verifyNoInteractions(chatModel);
    }

    @Test
    void shouldReturnMatchesFromModelResponse() {
        reply("""
                {"matches": [
                  {"requirement": "TDD", "status": "MET", "evidence": "TDD", "source": "skills.md",
                   "reasoning": "TDD is listed under testing."},
                  {"requirement": "CSS3", "status": "MISSING", "evidence": null, "source": null,
                   "reasoning": "No evidence for CSS3."}
                ]}""");

        List<RequirementMatch> result = underTest.judge(evidences);

        assertThat(result)
                .containsExactly(
                        new RequirementMatch(
                                "TDD", MatchStatus.MET, "TDD", "skills.md", "TDD is listed under testing."),
                        new RequirementMatch("CSS3", MatchStatus.MISSING, null, null, "No evidence for CSS3."));
    }

    @Test
    void shouldSendFormattedEvidenceToModel() {
        reply("{\"matches\": []}");

        underTest.judge(evidences);

        verify(chatModel).call(prompt.capture());
        String userText = prompt.getValue().getUserMessage().getText();
        assertThat(userText)
                .contains("Requirement 1: TDD")
                .contains("- [skills.md / Testing] JUnit 5, Mockito, TDD")
                .contains("Requirement 2: CSS3\nEvidence: none")
                .doesNotContain("0.652");
        assertThat(prompt.getValue().getSystemMessage().getText()).startsWith("You are a judge.");
    }

    @Test
    void shouldReturnEmptyListWhenModelReturnsNoMatchesField() {
        reply("{}");

        assertThat(underTest.judge(evidences)).isEmpty();
    }

    @Test
    void shouldFailWhenModelReturnsNoEntity() {
        reply("null");

        assertThatThrownBy(() -> underTest.judge(evidences))
                .isInstanceOf(LlmResponseException.class)
                .hasMessage("Judge returned no result");
    }

    @Test
    void formatShouldNumberRequirementsAndMarkMissingEvidence() {
        String result = FitJudgeService.format(evidences);

        assertThat(result).isEqualTo("""
                Requirement 1: TDD
                Evidence:
                - [skills.md / Testing] JUnit 5, Mockito, TDD

                Requirement 2: CSS3
                Evidence: none""");
    }

    @Test
    void formatShouldListEveryMatchAndHandleNullMatches() {
        String result = FitJudgeService.format(List.of(
                new RequirementEvidence(
                        "Teamwork",
                        List.of(
                                new ProfileMatch("CGI", "projects.md", 0.7, "Worked in a team of 8"),
                                new ProfileMatch("Soft skills", "skills.md", 0.6, "Pair programming"))),
                new RequirementEvidence("Kanban", null)));

        assertThat(result).isEqualTo("""
                Requirement 1: Teamwork
                Evidence:
                - [projects.md / CGI] Worked in a team of 8
                - [skills.md / Soft skills] Pair programming

                Requirement 2: Kanban
                Evidence: none""");
    }

    private void reply(String json) {
        // ChatClient copies the model's default options into every request
        when(chatModel.getOptions()).thenReturn(ChatOptions.builder().build());
        when(chatModel.call(any(Prompt.class)))
                .thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(json)))));
    }

    private static ByteArrayResource resource(String text) {
        return new ByteArrayResource(text.getBytes(StandardCharsets.UTF_8));
    }
}
