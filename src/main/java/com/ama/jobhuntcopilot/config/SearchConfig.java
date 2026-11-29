package com.ama.jobhuntcopilot.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings for profile search ({@code copilot.search.*}).
 *
 * @param minScore default similarity threshold (0..1) for profile searches
 */
@Validated
@ConfigurationProperties("copilot.search")
public record SearchConfig(
        @DecimalMin("0.0") @DecimalMax("1.0") double minScore) {}
