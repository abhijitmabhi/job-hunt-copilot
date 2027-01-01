package com.ama.jobhuntcopilot.dto;

import java.time.Instant;

public record FitReportSummary(
        Long id, String title, String company, FitVerdict verdict, Double score, Instant createdAt) {}
