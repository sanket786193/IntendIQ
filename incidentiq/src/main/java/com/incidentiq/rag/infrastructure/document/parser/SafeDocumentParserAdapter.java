package com.incidentiq.rag.infrastructure.document.parser;

import com.incidentiq.rag.application.port.out.DocumentParserPort;
import com.incidentiq.rag.domain.exception.DocumentParsingException;
import com.incidentiq.rag.domain.service.DocumentSanitizer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

/**
 * Hardened document extractor supporting plain text, Markdown, text-based PDF, and OOXML DOCX.
 * Validates actual file magic bytes, prevents archive bombs / Zip Slip, disables XXE,
 * and rejects macro-enabled files or documents without usable text.
 */
@Component
public class SafeDocumentParserAdapter implements DocumentParserPort {

    private static final int MAX_ZIP_ENTRIES = 200;
    private static final Pattern PDF_TEXT_OP = Pattern.compile("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj");
    private static final Pattern PDF_ARRAY_OP = Pattern.compile("\\[(.*?)\\]\\s*TJ", Pattern.DOTALL);
    private static final Pattern PDF_PAREN_ITEM = Pattern.compile("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)");
    private static final Pattern PDF_STREAM = Pattern.compile("stream\\r?\\n(.*?)\\r?\\nendstream", Pattern.DOTALL);

    @Override
    public ParsedDocument parse(
            String filename,
            String declaredContentType,
            byte[] rawBytes,
            long maxBytes,
            int maxChars
    ) {
        if (rawBytes == null || rawBytes.length == 0) {
            throw new DocumentParsingException("Uploaded document must not be empty");
        }
        if (rawBytes.length > maxBytes) {
            throw new DocumentParsingException("Uploaded document exceeds maximum allowed size of " + maxBytes + " bytes");
        }

        String lowerName = filename != null ? filename.toLowerCase(Locale.ROOT) : "";
        String lowerType = declaredContentType != null ? declaredContentType.toLowerCase(Locale.ROOT) : "";
        if (lowerName.endsWith(".docm") || lowerName.endsWith(".exe") || lowerName.endsWith(".sh")) {
            throw new DocumentParsingException("Unsupported or potentially executable file extension");
        }

        String detectedFormat;
        String extracted;
        Map<String, Object> metadata = new LinkedHashMap<>();

        if (startsWithAscii(rawBytes, "%PDF-")) {
            detectedFormat = "PDF";
            extracted = extractPdfText(rawBytes, maxChars, metadata);
        } else if (isZipHeader(rawBytes)) {
            detectedFormat = "DOCX";
            extracted = extractDocxText(rawBytes, maxBytes * 4L, maxChars, metadata);
        } else {
            // Plain text or Markdown: reject binary disguised content
            if (!looksLikeText(rawBytes)) {
                throw new DocumentParsingException("Unsupported binary format or corrupted file header");
            }
            if (lowerName.endsWith(".pdf") || lowerType.contains("pdf")) {
                throw new DocumentParsingException("File claims PDF type but lacks valid %PDF- signature");
            }
            if (lowerName.endsWith(".docx") || lowerType.contains("wordprocessingml")) {
                throw new DocumentParsingException("File claims DOCX type but lacks valid OOXML archive signature");
            }
            detectedFormat = (lowerName.endsWith(".md") || lowerType.contains("markdown")) ? "MARKDOWN" : "TEXT";
            extracted = new String(rawBytes, StandardCharsets.UTF_8);
        }

        String sanitized = DocumentSanitizer.sanitizeAndBound(extracted, maxChars);
        if (sanitized == null || sanitized.isBlank()) {
            throw new DocumentParsingException("Document contains no usable text after extraction (scanned OCR is not supported)");
        }
        return new ParsedDocument(detectedFormat, sanitized, Map.copyOf(metadata));
    }

    private String extractDocxText(byte[] rawBytes, long maxUncompressedBytes, int maxChars, Map<String, Object> meta) {
        long totalRead = 0;
        int entryCount = 0;
        boolean foundDocumentXml = false;
        StringBuilder extracted = new StringBuilder();

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(rawBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (++entryCount > MAX_ZIP_ENTRIES) {
                    throw new DocumentParsingException("OOXML archive exceeded maximum entry limit");
                }
                String name = entry.getName();
                if (name.contains("..")) {
                    throw new DocumentParsingException("Invalid archive path traversal entry");
                }
                if (name.endsWith(".bin") && name.contains("vbaProject")) {
                    throw new DocumentParsingException("Macro-enabled Office documents are prohibited");
                }
                byte[] entryBytes = readBoundedEntry(zis, maxUncompressedBytes - totalRead);
                totalRead += entryBytes.length;

                if ("word/document.xml".equals(name)) {
                    foundDocumentXml = true;
                    extracted.append(parseWordXmlSafely(entryBytes, maxChars));
                }
            }
        } catch (IOException ex) {
            throw new DocumentParsingException("Failed to parse DOCX archive: " + ex.getMessage(), ex);
        }

        if (!foundDocumentXml) {
            throw new DocumentParsingException("Archive is not a valid DOCX document (missing word/document.xml)");
        }
        meta.put("archiveEntries", entryCount);
        return extracted.toString();
    }

    private String parseWordXmlSafely(byte[] xmlBytes, int maxChars) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);

            Document doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xmlBytes));
            NodeList paragraphs = doc.getElementsByTagNameNS("*", "p");
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < paragraphs.getLength() && sb.length() < maxChars; i++) {
                String pText = paragraphs.item(i).getTextContent();
                if (pText != null && !pText.isBlank()) {
                    sb.append(pText.trim()).append("\n\n");
                }
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new DocumentParsingException("Malformed DOCX XML content: " + ex.getMessage(), ex);
        }
    }

    private String extractPdfText(byte[] rawBytes, int maxChars, Map<String, Object> meta) {
        // Basic bounded text-PDF parser supporting plain and FlateDecode content streams
        String iso = new String(rawBytes, StandardCharsets.ISO_8859_1);
        List<String> fragments = new ArrayList<>();
        extractPdfOperators(iso, fragments);

        Matcher streamMatcher = PDF_STREAM.matcher(iso);
        int decompressedStreams = 0;
        while (streamMatcher.find() && fragments.stream().mapToInt(String::length).sum() < maxChars) {
            String headerWindow = iso.substring(Math.max(0, streamMatcher.start() - 256), streamMatcher.start());
            if (headerWindow.contains("/FlateDecode")) {
                byte[] compressed = streamMatcher.group(1).getBytes(StandardCharsets.ISO_8859_1);
                byte[] inflated = inflateBounded(compressed, Math.min(2_000_000, maxChars * 2));
                if (inflated != null) {
                    decompressedStreams++;
                    extractPdfOperators(new String(inflated, StandardCharsets.ISO_8859_1), fragments);
                }
            }
        }
        meta.put("pdfFlateStreamsParsed", decompressedStreams);
        return String.join("\n", fragments);
    }

    private void extractPdfOperators(String content, List<String> out) {
        Matcher tj = PDF_TEXT_OP.matcher(content);
        while (tj.find()) {
            String decoded = unescapePdfLiteral(tj.group(1));
            if (!decoded.isBlank()) {
                out.add(decoded);
            }
        }
        Matcher array = PDF_ARRAY_OP.matcher(content);
        while (array.find()) {
            StringBuilder line = new StringBuilder();
            Matcher item = PDF_PAREN_ITEM.matcher(array.group(1));
            while (item.find()) {
                line.append(unescapePdfLiteral(item.group(1)));
            }
            String s = line.toString().trim();
            if (!s.isBlank()) {
                out.add(s);
            }
        }
    }

    private String unescapePdfLiteral(String s) {
        return s.replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\(", "(")
                .replace("\\)", ")")
                .replace("\\\\", "\\")
                .trim();
    }

    private byte[] inflateBounded(byte[] compressed, int maxBytes) {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(compressed);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            while (!inflater.finished()) {
                int count = inflater.inflate(buf);
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) {
                        break;
                    }
                } else {
                    if (out.size() + count > maxBytes) {
                        throw new DocumentParsingException("Compressed PDF stream exceeded decompression limit");
                    }
                    out.write(buf, 0, count);
                }
            }
            return out.toByteArray();
        } catch (DataFormatException ignored) {
            return null;
        } finally {
            inflater.end();
        }
    }

    private byte[] readBoundedEntry(ZipInputStream zis, long remainingBudget) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        long entryTotal = 0;
        while ((read = zis.read(buffer)) != -1) {
            entryTotal += read;
            if (entryTotal > remainingBudget) {
                throw new DocumentParsingException("OOXML uncompressed size exceeded archive expansion limit");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private boolean startsWithAscii(byte[] bytes, String prefix) {
        byte[] p = prefix.getBytes(StandardCharsets.US_ASCII);
        if (bytes.length < p.length) {
            return false;
        }
        for (int i = 0; i < p.length; i++) {
            if (bytes[i] != p[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean isZipHeader(byte[] bytes) {
        return bytes.length >= 4
                && bytes[0] == 0x50 && bytes[1] == 0x4B
                && bytes[2] == 0x03 && bytes[3] == 0x04;
    }

    private boolean looksLikeText(byte[] bytes) {
        int inspect = Math.min(bytes.length, 4096);
        int suspicious = 0;
        for (int i = 0; i < inspect; i++) {
            int b = bytes[i] & 0xFF;
            if (b == 0) {
                return false;
            }
            if (b < 0x09 || (b > 0x0D && b < 0x20)) {
                suspicious++;
            }
        }
        return suspicious <= Math.max(2, inspect / 25);
    }
}
