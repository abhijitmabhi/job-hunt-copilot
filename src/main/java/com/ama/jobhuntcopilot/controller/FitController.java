package com.ama.jobhuntcopilot.controller;

import com.ama.jobhuntcopilot.dto.FitReportDetails;
import com.ama.jobhuntcopilot.dto.FitReportResponse;
import com.ama.jobhuntcopilot.dto.FitReportSummary;
import com.ama.jobhuntcopilot.dto.ParseJobRequest;
import com.ama.jobhuntcopilot.service.FitReportService;
import com.ama.jobhuntcopilot.service.FitService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fit")
public class FitController {
    private final FitService fitService;
    private final FitReportService fitReportService;

    public FitController(FitService fitService, FitReportService fitReportService) {
        this.fitService = fitService;
        this.fitReportService = fitReportService;
    }

    @PostMapping("/check")
    public ResponseEntity<FitReportResponse> fitCheck(@Valid @RequestBody ParseJobRequest job) {
        return ResponseEntity.ok(fitService.fitCheck(job));
    }

    @GetMapping("/reports")
    public ResponseEntity<List<FitReportSummary>> getFitReports() {
        return ResponseEntity.ok(fitReportService.getFitReports());
    }

    @GetMapping("/reports/{id}")
    public ResponseEntity<FitReportDetails> getReportById(@PathVariable Long id) {
        return ResponseEntity.ok(fitReportService.findReportById(id));
    }
}
