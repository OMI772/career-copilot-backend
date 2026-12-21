package com.careercopilot.career_copilot_backend.resume;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

/**
 * Turns an uploaded resume or job description into plain text the LLM can read.
 * PDF via Apache PDFBox, DOCX by reading its word/document.xml, text as is.
 */
@Component
public class DocumentTextExtractor {

    /** Enough for a long resume; keeps prompts (and cost) bounded. */
    static final int MAX_CHARS = 20_000;

    public String extract(byte[] bytes, String contentType) {
        String text = switch (contentType) {
            case "application/pdf" -> pdf(bytes);
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> docx(bytes);
            default -> new String(bytes, StandardCharsets.UTF_8);
        };
        text = text.replace("\r", "").replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").strip();
        return text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) + "\n[truncated]" : text;
    }

    private static String pdf(byte[] bytes) {
        try (PDDocument doc = Loader.loadPDF(bytes)) {
            return new PDFTextStripper().getText(doc);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the PDF", e);
        }
    }

    /** A .docx file is a zip; the text is in word/document.xml, one <w:p> per paragraph. */
    private static String docx(byte[] bytes) {
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    String xml = new String(zip.readNBytes(5_000_000), StandardCharsets.UTF_8);
                    return xml.replaceAll("</w:p>", "\n")
                            .replaceAll("<[^>]+>", "")
                            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                            .replace("&quot;", "\"").replace("&apos;", "'");
                }
            }
            return "";
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the DOCX file", e);
        }
    }
}
