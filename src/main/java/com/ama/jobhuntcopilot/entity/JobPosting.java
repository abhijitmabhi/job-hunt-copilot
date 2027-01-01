package com.ama.jobhuntcopilot.entity;

import com.ama.jobhuntcopilot.dto.JobPostingResponse;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class JobPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String contentHash;
    private String sourceUrl;
    private String sourceText;
    private String title;
    private String company;

    @JdbcTypeCode(SqlTypes.JSON)
    private JobPostingResponse parsed;

    @CreationTimestamp
    private Instant createdAt;

    public JobPosting(String contentHash, String sourceUrl, String sourceText, JobPostingResponse parsed) {
        this.contentHash = contentHash;
        this.sourceUrl = sourceUrl;
        this.sourceText = sourceText;
        this.title = parsed.title();
        this.company = parsed.company();
        this.parsed = parsed;
    }
}
