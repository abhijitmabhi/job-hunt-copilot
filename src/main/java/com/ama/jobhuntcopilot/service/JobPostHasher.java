package com.ama.jobhuntcopilot.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;

/**
 * Identifies a job posting by its content: the same posting always gives the same 64-character SHA-256 hex string,
 * even if it was pasted or fetched with different whitespace.
 */
public final class JobPostHasher {

    private JobPostHasher() {}

    public static String hash(String jobPost) {
        if (jobPost == null || jobPost.isBlank()) {
            throw new IllegalArgumentException("Job post text must not be blank");
        }
        byte[] digest = sha256().digest(normalize(jobPost).getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    // NFC: "é" typed as one character or as "e" + accent gives the same bytes.
    // Whitespace: line breaks, tabs and repeated spaces differ between copy-paste and Jsoup, but not the posting.
    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC)
                .replaceAll("\\s+", " ")
                .strip();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }
}
