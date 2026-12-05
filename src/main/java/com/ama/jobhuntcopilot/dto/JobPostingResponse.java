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
        // true if the posting accepts English instead of German, e.g. "fluent German or English"
        boolean englishAccepted,
        BigDecimal salary,
        Seniority seniority,
        List<String> mustHaves,
        List<String> niceToHaves) {}
