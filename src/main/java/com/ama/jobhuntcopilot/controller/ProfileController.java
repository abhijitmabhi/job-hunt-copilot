package com.ama.jobhuntcopilot.controller;

import com.ama.jobhuntcopilot.dto.IngestResult;
import com.ama.jobhuntcopilot.dto.ProfileMatch;
import com.ama.jobhuntcopilot.service.IngestService;
import com.ama.jobhuntcopilot.service.ProfileSearchService;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final IngestService ingestService;
    private final ProfileSearchService searchService;

    public ProfileController(IngestService ingestService, ProfileSearchService searchService) {
        this.ingestService = ingestService;
        this.searchService = searchService;
    }

    @PostMapping("/ingest")
    public IngestResult ingest() {
        return ingestService.ingest();
    }

    /** GET: a read that is safe to repeat and costs no Claude tokens (only a local embedding call). */
    @GetMapping("/search")
    public List<ProfileMatch> search(
            @RequestParam @NotBlank @Size(max = 1_000) String q,
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int topK,
            // optional: without it, the configured default (copilot.search.min-score) is used;
            // pass minScore=0 to see every result with its score
            @RequestParam(required = false) @DecimalMin("0.0") @DecimalMax("1.0") Double minScore) {
        return minScore == null
                ? searchService.search(q, topK)
                : searchService.search(q, topK, minScore);
    }
}
