package com.ama.jobhuntcopilot.controller;

import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.service.FitService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fit")
public class FitController {
    private final FitService fitService;

    public FitController(FitService fitService) {
        this.fitService = fitService;
    }

    @PostMapping("/check")
    public ResponseEntity<FitReportResponse> fitCheck(@Valid @RequestBody ParseJobRequest job) {
        return ResponseEntity.ok(fitService.fitCheck(job));
    }
}
