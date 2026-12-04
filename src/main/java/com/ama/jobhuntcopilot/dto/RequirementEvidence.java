package com.ama.jobhuntcopilot.dto;

import java.util.List;

public record RequirementEvidence(String requirement, List<ProfileMatch> matches) {}
