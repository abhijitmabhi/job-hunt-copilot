package com.ama.jobhuntcopilot.service;

import com.ama.jobhuntcopilot.config.ProfileConfig;
import com.ama.jobhuntcopilot.dto.IngestResult;
import com.ama.jobhuntcopilot.repository.ProfileChunkRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.markdown.MarkdownDocumentReader;
import org.springframework.ai.reader.markdown.config.MarkdownDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;

@Service
public class IngestService {
    private static final Logger log = LoggerFactory.getLogger(IngestService.class);

    private final ProfileConfig profileConfig;
    private final VectorStore vectorStore;
    private final ProfileChunkRepository chunkRepository;
    private final TokenTextSplitter splitter =
            TokenTextSplitter.builder().withChunkSize(400).build();

    public IngestService(ProfileConfig profileConfig, VectorStore vectorStore, ProfileChunkRepository chunkRepository) {
        this.profileConfig = profileConfig;
        this.vectorStore = vectorStore;
        this.chunkRepository = chunkRepository;
    }

    private static String sha256(Path file) throws IOException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available in the JDK", e);
        }
    }

    private static Document withTitleInText(Document doc) {
        Object title = doc.getMetadata().get("title");
        if (title == null) {
            return doc;
        }
        return new Document(title + "\n" + doc.getText(), doc.getMetadata());
    }

    public IngestResult ingest() {
        try {
            List<Path> files = listProfileFiles();
            int skipped = 0;
            int embedded = 0;

            for (Path file : files) {
                String source = file.getFileName().toString();
                String hash = sha256(file);

                // 1. Unchanged since the last ingest? Then there is nothing to do, and no embedding call.
                if (chunkRepository.existsVersion(source, hash)) {
                    log.info("ingest: {} unchanged, skipped", source);
                    skipped++;
                    continue;
                }

                // 2. Extract + Transform
                List<Document> chunks = toChunks(file, source, hash);

                // 3. Load: add the new version FIRST (embedding happens here)...
                vectorStore.add(chunks);
                // ...THEN delete the old version of this file.
                int removed = chunkRepository.deleteOtherVersions(source, hash);

                log.info("ingest: {} changed, embedded {} chunks, removed {} old", source, chunks.size(), removed);
                embedded += chunks.size();
            }

            // 4. Chunks of files that were deleted from the folder must disappear from search too.
            List<String> sources =
                    files.stream().map(f -> f.getFileName().toString()).toList();
            int orphans = chunkRepository.deleteSourcesNotIn(sources);
            if (orphans > 0) {
                log.info("ingest: removed {} chunks of deleted files", orphans);
            }

            log.info("ingest: files={}, skipped={}, embeddedChunks={}", files.size(), skipped, embedded);
            return new IngestResult(files.size(), skipped, embedded);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read profile files", e);
        }
    }

    private List<Document> toChunks(Path file, String source, String hash) {
        MarkdownDocumentReaderConfig config = MarkdownDocumentReaderConfig.builder()
                .withHorizontalRuleCreateDocument(true)
                .withIncludeCodeBlock(true)
                .withIncludeBlockquote(true)
                .withAdditionalMetadata("type", ProfileChunkRepository.TYPE_PROFILE)
                .withAdditionalMetadata("source", source)
                .withAdditionalMetadata("hash", hash)
                .build();
        List<Document> documents = new MarkdownDocumentReader(new FileSystemResource(file), config).get();

        List<Document> useful = documents.stream()
                .filter(d -> d.getText() != null && !d.getText().isBlank())
                .map(IngestService::withTitleInText)
                .toList();

        return splitter.apply(useful);
    }

    private List<Path> listProfileFiles() throws IOException {
        Path dir = profileConfig.dir().getFile().toPath();
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(Files::isRegularFile)
                    .filter(p ->
                            p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".md"))
                    .sorted()
                    .toList();
        }
    }
}
