package com.ama.jobhuntcopilot.dto;

import java.math.BigDecimal;
import java.util.List;

public record JobPostingResponse(
        String title,
        String company,
        String location,
        WorkModel workModel,
        String language,
        List<String> mustHaves,
        List<String> niceToHaves,
        BigDecimal salary,
        Seniority seniority) {
}
