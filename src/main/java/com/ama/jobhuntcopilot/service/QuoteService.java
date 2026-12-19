package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.dto.MatchStatus;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.dto.RequirementEvidence;
import com.ama.jobhuntcopilot.dto.RequirementMatch;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class QuoteService {
    static final String NOT_FOUND = "Quote not found in profile";
    static final String NOT_JUDGED = "Not judged";

    private static Optional<ProfileMatch> findQuote(String quote, List<ProfileMatch> chunks) {
        if (quote == null || quote.isBlank()) {
            return Optional.empty();
        }
        String normalizedQuote = normalize(quote);
        return chunks.stream()
                .filter(chunk -> normalize(chunk.text()).contains(normalizedQuote))
                .findFirst();
    }

    private static RequirementMatch downgrade(RequirementMatch match) {
        if (match.status() == MatchStatus.MET) {
            return new RequirementMatch(
                    match.requirement(), MatchStatus.PARTIAL, match.evidence(), match.source(), NOT_FOUND);
        }
        return new RequirementMatch(match.requirement(), MatchStatus.MISSING, null, null, NOT_FOUND);
    }

    private static String label(ProfileMatch chunk) {
        return chunk.source() + " / " + chunk.title();
    }

    private static String normalize(String text) {
        return text == null
                ? ""
                : text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    public List<RequirementMatch> verify(List<RequirementMatch> judged, List<RequirementEvidence> evidences) {
        Map<String, RequirementMatch> byRequirement = judged.stream()
                .collect(
                        Collectors.toMap(RequirementMatch::requirement, Function.identity(), (first, second) -> first));

        return evidences.stream()
                .map(evidence -> verifyOne(byRequirement.get(evidence.requirement()), evidence))
                .toList();
    }

    private RequirementMatch verifyOne(RequirementMatch match, RequirementEvidence evidence) {
        if (match == null) {
            return new RequirementMatch(evidence.requirement(), MatchStatus.MISSING, null, null, NOT_JUDGED);
        }
        if (match.status() == MatchStatus.MISSING) {
            return match;
        }

        List<ProfileMatch> chunks = evidence.matches() == null ? List.of() : evidence.matches();
        return findQuote(match.evidence(), chunks)
                .map(chunk -> new RequirementMatch(
                        match.requirement(), match.status(), match.evidence(), label(chunk), match.reasoning()))
                .orElseGet(() -> downgrade(match));
    }
}
