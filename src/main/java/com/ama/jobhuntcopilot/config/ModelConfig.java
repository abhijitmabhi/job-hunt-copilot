package com.ama.jobhuntcopilot.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "copilot.models")
public record ModelConfig(@NotBlank String parser, @NotBlank String judge) {}
