package com.incidentiq.rag.application.chunking;

import com.incidentiq.rag.domain.model.ChunkMetadata;
import com.incidentiq.rag.domain.model.ChunkingMode;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.service.ChecksumCalculator;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic token-aware chunking strategy supporting fixed-token, paragraph, and
 * heading-aware splitting while preserving technical code blocks, section titles, and page markers.
 * Token counts are approximated at ~4 UTF-8 characters per token.
 */
@Component
public class HeadingAwareChunker implements ChunkingStrategy {

    private static final int CHARS_PER_TOKEN = 4;
    private static final Pattern HEADING_LINE = Pattern.compile("^(#{1,4})\\s+(.+)$");
    private static final Pattern SECTION_COLON_LINE = Pattern.compile(
            "^(Title|Symptoms|Diagnostic procedures|Potential remediation|Root Cause|Mitigation|Resolution|Lessons Learned|Preventive Actions):\\s*$",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PAGE_MARKER = Pattern.compile("\\[Page\\s+(\\d+)\\]", Pattern.CASE_INSENSITIVE);

    @Override
    public List<DocumentChunk> chunk(
            KnowledgeDocument document,
            UUID documentVersionId,
            int revision,
            String sanitizedContent,
            ChunkingMode mode,
            int targetTokens,
            int overlapTokens,
            int maxChunkTokens,
            int maxChunksPerDocument,
            Instant now
    ) {
        if (sanitizedContent == null || sanitizedContent.isBlank()) {
            return List.of();
        }
        int safeTargetChars = Math.max(200, Math.min(targetTokens, maxChunkTokens) * CHARS_PER_TOKEN);
        int safeOverlapChars = Math.min(safeTargetChars / 2, Math.max(0, overlapTokens) * CHARS_PER_TOKEN);
        int safeMaxChars = Math.max(safeTargetChars, maxChunkTokens * CHARS_PER_TOKEN);

        List<SectionSlice> sections = mode == ChunkingMode.FIXED_TOKEN
                ? List.of(new SectionSlice(document.getTitle(), null, sanitizedContent))
                : splitSections(sanitizedContent, document.getTitle());

        List<DocumentChunk> chunks = new ArrayList<>();
        int index = 0;

        for (SectionSlice section : sections) {
            if (chunks.size() >= maxChunksPerDocument) {
                break;
            }
            List<String> units = splitIntoBoundedUnits(section.body(), safeTargetChars, safeOverlapChars, safeMaxChars);
            for (String unit : units) {
                if (chunks.size() >= maxChunksPerDocument) {
                    break;
                }
                String trimmed = unit.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String contentWithHeading = (mode == ChunkingMode.HEADING_AWARE
                        && section.heading() != null
                        && !trimmed.startsWith(section.heading()))
                        ? section.heading() + "\n" + trimmed
                        : trimmed;

                if (contentWithHeading.length() > safeMaxChars) {
                    contentWithHeading = contentWithHeading.substring(0, safeMaxChars);
                }

                String chunkHash = ChecksumCalculator.sha256Hex(contentWithHeading);
                int tokens = estimateTokens(contentWithHeading);
                ChunkMetadata metadata = new ChunkMetadata(
                        document.getTitle(),
                        document.getDocumentType(),
                        document.getSourceType(),
                        document.getCategory(),
                        document.getSourceResourceId(),
                        document.getServiceId(),
                        document.getEnvironment(),
                        document.getVerificationStatus(),
                        section.heading(),
                        section.pageNumber(),
                        revision
                );
                chunks.add(new DocumentChunk(
                        UUID.nameUUIDFromBytes((documentVersionId + ":" + index).getBytes()),
                        document.getProjectId(),
                        document.getId(),
                        documentVersionId,
                        index++,
                        section.heading(),
                        section.pageNumber(),
                        contentWithHeading,
                        chunkHash,
                        metadata,
                        tokens,
                        now
                ));
            }
        }
        return List.copyOf(chunks);
    }

    private List<SectionSlice> splitSections(String text, String defaultHeading) {
        String[] lines = text.split("\n", -1);
        List<SectionSlice> sections = new ArrayList<>();
        String currentHeading = defaultHeading;
        Integer currentPage = null;
        StringBuilder currentBody = new StringBuilder();
        boolean inCodeFence = false;

        for (String line : lines) {
            if (line.trim().startsWith("```")) {
                inCodeFence = !inCodeFence;
                currentBody.append(line).append('\n');
                continue;
            }
            Matcher pageMatcher = PAGE_MARKER.matcher(line);
            if (pageMatcher.find()) {
                currentPage = Integer.parseInt(pageMatcher.group(1));
            }
            if (!inCodeFence) {
                Matcher h = HEADING_LINE.matcher(line.trim());
                Matcher sec = SECTION_COLON_LINE.matcher(line.trim());
                if (h.matches() || sec.matches()) {
                    if (!currentBody.toString().isBlank()) {
                        sections.add(new SectionSlice(currentHeading, currentPage, currentBody.toString()));
                        currentBody.setLength(0);
                    }
                    currentHeading = h.matches() ? h.group(2).trim() : line.trim().replace(":", "");
                    continue;
                }
            }
            currentBody.append(line).append('\n');
        }
        if (!currentBody.toString().isBlank()) {
            sections.add(new SectionSlice(currentHeading, currentPage, currentBody.toString()));
        }
        return sections.isEmpty() ? List.of(new SectionSlice(defaultHeading, null, text)) : sections;
    }

    private List<String> splitIntoBoundedUnits(String body, int targetChars, int overlapChars, int maxChars) {
        String[] paragraphs = body.split("\\n\\s*\\n");
        List<String> units = new ArrayList<>();
        StringBuilder current = new StringBuilder();

        for (String para : paragraphs) {
            String cleanPara = para.trim();
            if (cleanPara.isEmpty()) {
                continue;
            }
            if (cleanPara.length() > maxChars) {
                if (!current.isEmpty()) {
                    units.add(current.toString());
                    current.setLength(0);
                }
                int start = 0;
                while (start < cleanPara.length()) {
                    int end = Math.min(cleanPara.length(), start + targetChars);
                    units.add(cleanPara.substring(start, end));
                    if (end >= cleanPara.length()) {
                        break;
                    }
                    start = Math.max(start + 1, end - overlapChars);
                }
                continue;
            }
            if (!current.isEmpty() && current.length() + cleanPara.length() + 2 > targetChars) {
                String completed = current.toString();
                units.add(completed);
                current.setLength(0);
                if (overlapChars > 0 && completed.length() > overlapChars) {
                    String tail = completed.substring(completed.length() - overlapChars);
                    int space = tail.indexOf(' ');
                    if (space > 0 && space + 1 < tail.length()) {
                        tail = tail.substring(space + 1);
                    }
                    current.append(tail).append("\n\n");
                }
            }
            if (!current.isEmpty()) {
                current.append("\n\n");
            }
            current.append(cleanPara);
        }
        if (!current.isEmpty()) {
            units.add(current.toString());
        }
        return units;
    }

    public static int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return Math.max(1, (text.length() + CHARS_PER_TOKEN - 1) / CHARS_PER_TOKEN);
    }

    private record SectionSlice(String heading, Integer pageNumber, String body) {
    }
}
