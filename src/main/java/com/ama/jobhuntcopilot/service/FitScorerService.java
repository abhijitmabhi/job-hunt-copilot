package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.MatchStatus;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class FitScorerService {
    public Double score(List<RequirementMatch> matches) {
        if (matches.isEmpty()) {
            return null;
        }

        double average = matches.stream()
                .mapToDouble(x -> x.status().getScore())
                .average()
                .orElseThrow(() -> new IllegalStateException("No average score available"));

        return (double) Math.round(average * 100);
    }

    public List<String> gaps(List<RequirementMatch> matches) {
        return matches.stream()
                .filter(x -> x.status() == MatchStatus.MISSING)
                .map(RequirementMatch::requirement)
                .toList();
    }
}
