package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ama.jobhuntcopilot.dto.MatchStatus;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import java.util.List;
import org.junit.jupiter.api.Test;

class FitScorerServiceTest {
    private final FitScorerService underTest = new FitScorerService();

    // Score
    @Test
    void shouldCalculateFitScore100() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MET, "Evidence 1", "Source 1", "Title 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MET, "Evidence 2", "Source 2", "Title 2"));

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isEqualTo(100.0);
    }

    @Test
    void shouldCalculateFitScore0() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MISSING, "Evidence 1", "Source 1", "Title 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MISSING, "Evidence 2", "Source 2", "Title 2"));

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isEqualTo(0.0);
    }

    @Test
    void shouldCalculateFitScore50() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MET, "Evidence 1", "Source 1", "Title 1"),
                new RequirementMatch("Requirement 2", MatchStatus.PARTIAL, "Evidence 2", "Source 2", "Title 2"),
                new RequirementMatch("Requirement 3", MatchStatus.MISSING, "Evidence 3", "Source 3", "Title 3"));

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isEqualTo(50.0);
    }

    @Test
    void shouldCalculateFitScore83() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MET, "Evidence 1", "Source 1", "Title 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MET, "Evidence 2", "Source 2", "Title 2"),
                new RequirementMatch("Requirement 3", MatchStatus.PARTIAL, "Evidence 3", "Source 3", "Title 3"));

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isEqualTo(83.0);
    }

    @Test
    void shouldReturnFitScoreNull() {
        // Given
        List<RequirementMatch> matches = List.of();

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isNull();
    }

    @Test
    void shouldRoundFitScoreToNearestWholeNumber() {
        // Given: 2 of 3 met = 66.67
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MET, "Evidence 1", "Source 1", "Reasoning 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MET, "Evidence 2", "Source 2", "Reasoning 2"),
                new RequirementMatch("Requirement 3", MatchStatus.MISSING, null, null, "Reasoning 3"));

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isEqualTo(67.0);
    }

    @Test
    void shouldRoundHalfFitScoreUp() {
        // Given: 1 partial of 4 = 0.5 / 4 = 12.5
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.PARTIAL, "Evidence 1", "Source 1", "Reasoning 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MISSING, null, null, "Reasoning 2"),
                new RequirementMatch("Requirement 3", MatchStatus.MISSING, null, null, "Reasoning 3"),
                new RequirementMatch("Requirement 4", MatchStatus.MISSING, null, null, "Reasoning 4"));

        // When
        Double fitScore = underTest.score(matches);

        // Then
        assertThat(fitScore).isEqualTo(13.0);
    }

    // Gaps
    @Test
    void shouldIdentifyGaps() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MET, "Evidence 1", "Source 1", "Title 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MISSING, "Evidence 2", "Source 2", "Title 2"),
                new RequirementMatch("Requirement 3", MatchStatus.MISSING, "Evidence 3", "Source 3", "Title 3"));
        // When
        List<String> gaps = underTest.gaps(matches);

        // Then
        assertThat(gaps).containsExactly("Requirement 2", "Requirement 3");
    }

    @Test
    void shouldNotIdentifyGapsWhenNoGapsArePresent() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.MET, "Evidence 1", "Source 1", "Title 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MET, "Evidence 2", "Source 2", "Title 2"),
                new RequirementMatch("Requirement 3", MatchStatus.MET, "Evidence 3", "Source 3", "Title 3"));
        // When
        List<String> gaps = underTest.gaps(matches);

        // Then
        assertThat(gaps).isEmpty();
    }

    @Test
    void shouldReturnEmptyGapsWhenNoMatches() {
        // Given
        List<RequirementMatch> matches = List.of();
        // When
        List<String> gaps = underTest.gaps(matches);

        // Then
        assertThat(gaps).isEmpty();
    }

    @Test
    void shouldNotTreatPartialMatchAsGap() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Requirement 1", MatchStatus.PARTIAL, "Evidence 1", "Source 1", "Reasoning 1"),
                new RequirementMatch("Requirement 2", MatchStatus.MISSING, null, null, "Reasoning 2"));

        // When
        List<String> gaps = underTest.gaps(matches);

        // Then
        assertThat(gaps).containsExactly("Requirement 2");
    }

    @Test
    void shouldKeepRequirementOrderInGaps() {
        // Given
        List<RequirementMatch> matches = List.of(
                new RequirementMatch("Kubernetes", MatchStatus.MISSING, null, null, "Reasoning 1"),
                new RequirementMatch("Java", MatchStatus.MET, "Evidence 2", "Source 2", "Reasoning 2"),
                new RequirementMatch("AWS", MatchStatus.MISSING, null, null, "Reasoning 3"));

        // When
        List<String> gaps = underTest.gaps(matches);

        // Then
        assertThat(gaps).containsExactly("Kubernetes", "AWS");
    }
}
