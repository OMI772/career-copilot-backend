package com.careercopilot.career_copilot_backend.linkedin;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

/**
 * Builds the small "what I learned" PDF that goes with a LinkedIn post:
 * a title, then one heading and paragraph per section, wrapped across pages.
 */
@Component
public class LearningPdfGenerator {

    /** One section of the PDF. */
    public record Section(String heading, String body) {
    }

    /** @param pages page count, shown on the approval card */
    public record Pdf(byte[] bytes, int pages) {
    }

    private static final float MARGIN = 56;
    private static final float WIDTH = PDRectangle.A4.getWidth() - 2 * MARGIN;

    private final PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private final PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

    public Pdf generate(String title, List<Section> sections) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Writer writer = new Writer(doc);
            writer.paragraph(title, bold, 20, 28);
            writer.gap(8);
            for (Section s : sections) {
                writer.paragraph(s.heading(), bold, 13, 18);
                writer.paragraph(s.body(), regular, 11, 16);
                writer.gap(10);
            }
            writer.close();
            doc.save(out);
            return new Pdf(out.toByteArray(), doc.getNumberOfPages());
        } catch (IOException e) {
            throw new UncheckedIOException("Could not build the PDF", e);
        }
    }

    /** Keeps track of the current page and y position; starts a new page when full. */
    private final class Writer {
        private final PDDocument doc;
        private PDPageContentStream stream;
        private float y;

        Writer(PDDocument doc) throws IOException {
            this.doc = doc;
            newPage();
        }

        void paragraph(String text, PDType1Font font, float size, float leading) throws IOException {
            for (String raw : safe(text).split("\n")) {
                for (String line : wrap(raw, font, size)) {
                    if (y - leading < MARGIN) {
                        newPage();
                    }
                    y -= leading;
                    stream.beginText();
                    stream.setFont(font, size);
                    stream.newLineAtOffset(MARGIN, y);
                    stream.showText(line);
                    stream.endText();
                }
            }
        }

        void gap(float points) {
            y -= points;
        }

        void close() throws IOException {
            stream.close();
        }

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            stream = new PDPageContentStream(doc, page);
            y = PDRectangle.A4.getHeight() - MARGIN;
        }

        private List<String> wrap(String text, PDType1Font font, float size) throws IOException {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (font.getStringWidth(candidate) / 1000 * size > WIDTH && !line.isEmpty()) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            lines.add(line.toString());
            return lines;
        }
    }

    /**
     * The built-in PDF fonts only know Western characters (WinAnsi). Swap curly
     * quotes and dashes for plain ones, drop accents, and replace anything else
     * (emoji, CJK) with "?" instead of crashing.
     */
    static String safe(String text) {
        String t = (text == null ? "" : text)
                .replace('\u2018', '\'').replace('\u2019', '\'')
                .replace('\u201C', '"').replace('\u201D', '"')
                .replace('\u2013', '-').replace('\u2014', '-').replace('\u2022', '-')
                .replace("\u2026", "...").replace('\t', ' ').replace("\r", "");
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder out = new StringBuilder();
        t.codePoints().forEach(cp -> out.append(cp == '\n' || (cp >= 32 && cp < 127) ? (char) cp : '?'));
        return out.toString();
    }
}
