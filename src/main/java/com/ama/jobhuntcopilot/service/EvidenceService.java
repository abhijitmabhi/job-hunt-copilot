package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class EvidenceService {
    private final ProfileSearchService profileSearchService;

    public EvidenceService(ProfileSearchService profileSearchService) {
        this.profileSearchService = profileSearchService;
    }

    public List<RequirementEvidence> findEvidenceForRequirements(List<String> requirements, int topK) {
        return requirements.stream()
                .map(requirement ->
                        new RequirementEvidence(requirement, profileSearchService.searchEvidence(requirement, topK)))
                .toList();
    }
}
