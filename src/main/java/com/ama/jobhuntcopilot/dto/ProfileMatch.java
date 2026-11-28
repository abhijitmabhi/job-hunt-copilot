package com.ama.jobhuntcopilot.dto;

/** One profile section found by a similarity search. Score: 0..1, higher means more similar. */
public record ProfileMatch(
        String title,
        String source,
        double score,
        String text
) {
}
