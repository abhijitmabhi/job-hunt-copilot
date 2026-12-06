package com.ama.jobhuntcopilot.dto;

public record RequirementMatch(
        String requirement, MatchStatus status, String evidence, String source, String reasoning) {}
