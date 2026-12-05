package com.ama.jobhuntcopilot.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EvidenceServiceTest {
    @Mock
    private ProfileSearchService profileSearchService;

    @InjectMocks
    private EvidenceService underTest;

    @Test
    void shouldFindEvidenceForRequirements() {
        // given
        ProfileMatch javaMatch1 = new ProfileMatch("Experience", "cv.md", 0.95, "Experienced in Java 17+");
        ProfileMatch javaMatch2 = new ProfileMatch("Skills", "skills.md", 0.90, "Proficient in Java 17+");
        ProfileMatch springMatch = new ProfileMatch("Projects", "cv.md", 0.80, "Built REST APIs with Spring Boot");
        when(profileSearchService.searchEvidence("Java 17+", 3)).thenReturn(List.of(javaMatch1, javaMatch2));
        when(profileSearchService.searchEvidence("Spring Boot", 3)).thenReturn(List.of(springMatch));

        // when
        List<RequirementEvidence> result = underTest.findEvidenceForRequirements(List.of("Java 17+", "Spring Boot"), 3);

        // then
        assertThat(result)
                .containsExactly(
                        new RequirementEvidence("Java 17+", List.of(javaMatch1, javaMatch2)),
                        new RequirementEvidence("Spring Boot", List.of(springMatch)));
    }

    @Test
    void shouldReturnEmptyMatchesWhenProfileHasNoEvidence() {
        // given
        when(profileSearchService.searchEvidence("Kubernetes", 3)).thenReturn(List.of());

        // when
        List<RequirementEvidence> result = underTest.findEvidenceForRequirements(List.of("Kubernetes"), 3);

        // then
        assertThat(result).containsExactly(new RequirementEvidence("Kubernetes", List.of()));
    }

    @Test
    void shouldPassTopKToSearch() {
        // when
        underTest.findEvidenceForRequirements(List.of("Java 17+"), 5);

        // then
        verify(profileSearchService).searchEvidence("Java 17+", 5);
    }

    @Test
    void shouldNotSearchWhenThereAreNoRequirements() {
        // when
        List<RequirementEvidence> result = underTest.findEvidenceForRequirements(List.of(), 3);

        // then
        assertThat(result).isEmpty();
        verifyNoInteractions(profileSearchService);
    }
}
