package com.ama.jobhuntcopilot.config;

import com.ama.jobhuntcopilot.dto.Cefr;
import com.ama.jobhuntcopilot.dto.WorkModel;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("copilot.candidate")
public record CandidatePreferences(
        @NotNull Cefr germanLevel,
        @NotEmpty List<String> cities,
        @NotEmpty Set<WorkModel> acceptedWorkModels,
        @NotNull Boolean willingToRelocate,
        BigDecimal salaryFloor) {}
