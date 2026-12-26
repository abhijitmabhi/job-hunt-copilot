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
}
