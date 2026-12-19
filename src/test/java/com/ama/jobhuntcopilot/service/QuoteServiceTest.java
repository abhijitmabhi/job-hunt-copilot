package com.ama.jobhuntcopilot.service;

import static com.ama.jobhuntcopilot.dto.MatchStatus.MET;
import static com.ama.jobhuntcopilot.dto.MatchStatus.MISSING;
import static com.ama.jobhuntcopilot.dto.MatchStatus.PARTIAL;
import static org.assertj.core.api.Assertions.assertThat;

import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class QuoteServiceTest {
    private static final ProfileMatch CV_EXPERIENCE =
            new ProfileMatch("Experience", "cv.md", 0.9, "Backend developer.\n5 years   of Java 17 and Spring Boot.");
    private static final ProfileMatch SKILLS =
            new ProfileMatch("Skills", "skills.md", 0.7, "Java, Kotlin, Docker");

    private final QuoteService underTest = new QuoteService();

    @Test
    void shouldKeepMetMatchAndSetSourceWhenQuoteIsFound() {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, "5 years of Java 17", "llm-guess", "Strong Java");
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result)
                .containsExactly(
                        new RequirementMatch("Java", MET, "5 years of Java 17", "cv.md / Experience", "Strong Java"));
    }

    @Test
    void shouldMatchQuoteIgnoringCaseAndWhitespace() {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, "  5 YEARS of\tjava 17  ", null, "Strong Java");
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result.getFirst().status()).isEqualTo(MET);
        assertThat(result.getFirst().source()).isEqualTo("cv.md / Experience");
    }

    @Test
    void shouldMatchQuoteSpanningLineBreakInChunk() {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, "backend developer. 5 years", null, "ok");
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result.getFirst().status()).isEqualTo(MET);
    }

    @Test
    void shouldUseFirstChunkContainingQuoteAsSource() {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, "Java", null, "ok");
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(SKILLS, CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result.getFirst().source()).isEqualTo("skills.md / Skills");
    }

    @Test
    void shouldKeepPartialMatchWhenQuoteIsFound() {
        // given
        RequirementMatch judged = new RequirementMatch("Docker", PARTIAL, "Docker", null, "Only listed as a skill");
        RequirementEvidence evidence = new RequirementEvidence("Docker", List.of(SKILLS));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result)
                .containsExactly(new RequirementMatch(
                        "Docker", PARTIAL, "Docker", "skills.md / Skills", "Only listed as a skill"));
    }

    @Test
    void shouldDowngradeMetToPartialWhenQuoteIsNotFound() {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, "Senior Java Developer", "cv.md", "Strong Java");
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE, SKILLS));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result)
                .containsExactly(new RequirementMatch(
                        "Java", PARTIAL, "Senior Java Developer", "cv.md", QuoteService.NOT_FOUND));
    }

    @Test
    void shouldDowngradePartialToMissingWhenQuoteIsNotFound() {
        // given
        RequirementMatch judged = new RequirementMatch("Kubernetes", PARTIAL, "Ran k8s clusters", "cv.md", "Some k8s");
        RequirementEvidence evidence = new RequirementEvidence("Kubernetes", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result)
                .containsExactly(new RequirementMatch("Kubernetes", MISSING, null, null, QuoteService.NOT_FOUND));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t\n"})
    void shouldDowngradeWhenQuoteIsBlank(String quote) {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, quote, null, "Strong Java");
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result.getFirst().status()).isEqualTo(PARTIAL);
        assertThat(result.getFirst().reasoning()).isEqualTo(QuoteService.NOT_FOUND);
    }

    @Test
    void shouldDowngradeWhenEvidenceHasNoChunks() {
        // given
        RequirementMatch judged = new RequirementMatch("Java", MET, "Java 17", null, "Strong Java");

        // when
        List<RequirementMatch> result = underTest.verify(
                List.of(judged, new RequirementMatch("Spring", MET, "Spring Boot", null, "ok")),
                List.of(new RequirementEvidence("Java", null), new RequirementEvidence("Spring", List.of())));

        // then
        assertThat(result).extracting(RequirementMatch::status).containsExactly(PARTIAL, PARTIAL);
    }

    @Test
    void shouldReturnMissingMatchUnchanged() {
        // given
        RequirementMatch judged = new RequirementMatch("Go", MISSING, null, null, "No Go experience");
        RequirementEvidence evidence = new RequirementEvidence("Go", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(judged), List.of(evidence));

        // then
        assertThat(result).containsExactly(judged);
    }

    @Test
    void shouldMarkRequirementAsNotJudgedWhenJudgeSkippedIt() {
        // given
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(List.of(), List.of(evidence));

        // then
        assertThat(result)
                .containsExactly(new RequirementMatch("Java", MISSING, null, null, QuoteService.NOT_JUDGED));
    }

    @Test
    void shouldFollowEvidenceOrderAndDropMatchesForUnknownRequirements() {
        // given
        List<RequirementMatch> judged = List.of(
                new RequirementMatch("Docker", MET, "Docker", null, "ok"),
                new RequirementMatch("Invented by LLM", MET, "Java", null, "hallucinated requirement"),
                new RequirementMatch("Java", MET, "Java 17", null, "ok"));
        List<RequirementEvidence> evidences = List.of(
                new RequirementEvidence("Java", List.of(CV_EXPERIENCE)),
                new RequirementEvidence("Docker", List.of(SKILLS)));

        // when
        List<RequirementMatch> result = underTest.verify(judged, evidences);

        // then
        assertThat(result).extracting(RequirementMatch::requirement).containsExactly("Java", "Docker");
    }

    @Test
    void shouldUseFirstJudgementWhenRequirementIsJudgedTwice() {
        // given
        List<RequirementMatch> judged = List.of(
                new RequirementMatch("Java", MET, "Java 17", null, "first"),
                new RequirementMatch("Java", MISSING, null, null, "second"));
        RequirementEvidence evidence = new RequirementEvidence("Java", List.of(CV_EXPERIENCE));

        // when
        List<RequirementMatch> result = underTest.verify(judged, List.of(evidence));

        // then
        assertThat(result).singleElement().satisfies(match -> {
            assertThat(match.status()).isEqualTo(MET);
            assertThat(match.reasoning()).isEqualTo("first");
        });
    }

    @Test
    void shouldReturnEmptyListWhenThereIsNoEvidence() {
        assertThat(underTest.verify(List.of(new RequirementMatch("Java", MET, "Java", null, "ok")), List.of()))
                .isEmpty();
    }
}
