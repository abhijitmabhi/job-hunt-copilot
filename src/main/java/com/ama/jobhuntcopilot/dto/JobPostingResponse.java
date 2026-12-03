package com.ama.jobhuntcopilot.dto;

import java.math.BigDecimal;
import java.util.List;

public record JobPostingResponse(
        String title,
        String company,
        String location,
        WorkModel workModel,
        Cefr germanLanguageLevel,
        boolean germanLanguageRequired,
        BigDecimal salary,
        Seniority seniority,
        List<String> mustHaves,
        List<String> niceToHaves) {}
