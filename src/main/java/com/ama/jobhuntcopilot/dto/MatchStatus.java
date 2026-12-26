package com.ama.jobhuntcopilot.dto;

import lombok.Getter;

@Getter
public enum MatchStatus {
    MET(1.0),
    PARTIAL(0.5),
    MISSING(0.0);

    private final double score;

    MatchStatus(double score) {
        this.score = score;
    }
}
