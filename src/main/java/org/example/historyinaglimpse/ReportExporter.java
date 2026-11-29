package org.example.historyinaglimpse;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public final class ReportExporter {

    private static final float MARGIN = 50;
    private static final float FONT_SIZE = 11;
    private static final float LINE_HEIGHT = 16;

    private ReportExporter() {
    }

    // Export the generated report as a text file.
    public static void exportText(String report, File file)
            throws IOException {

        Files.writeString(
                file.toPath(),
                report,
                StandardCharsets.UTF_8
        );
    }

    // Export the generated report as a PDF document.
    public static void exportPdf(String report, File file)
            throws IOException {

        try (PDDocument document = new PDDocument()) {

            PDType1Font regularFont = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA
            );

            PDType1Font boldFont = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD
            );

            float pageWidth = PDRectangle.LETTER.getWidth();
            float pageHeight = PDRectangle.LETTER.getHeight();
            float availableWidth = pageWidth - (2 * MARGIN);

            List<String> lines = wrapText(
                    report, regularFont, availableWidth
            );

            int linesPerPage = (int) (
                    (pageHeight - 2 * MARGIN - 65) / LINE_HEIGHT
            );

            int totalPages = Math.max(
                    1,
                    (lines.size() + linesPerPage - 1) / linesPerPage
            );

            for (int pageNumber = 0;
                 pageNumber < totalPages;
                 pageNumber++) {

                PDPage page = new PDPage(PDRectangle.LETTER);
                document.addPage(page);

                try (PDPageContentStream content =
                             new PDPageContentStream(document, page)) {

                    // Report header
                    content.setNonStrokingColor(35, 55, 80);

                    content.beginText();
                    content.setFont(boldFont, 18);
                    content.newLineAtOffset(
                            MARGIN, pageHeight - MARGIN
                    );
                    content.showText("History in a Glimpse");
                    content.endText();

                    // Header separator
                    content.setStrokingColor(35, 55, 80);
                    content.setLineWidth(1);
                    content.moveTo(
                            MARGIN, pageHeight - MARGIN - 15
                    );
                    content.lineTo(
                            pageWidth - MARGIN,
                            pageHeight - MARGIN - 15
                    );
                    content.stroke();

                    // Report content
                    content.setNonStrokingColor(40, 40, 40);

                    content.beginText();
                    content.setFont(regularFont, FONT_SIZE);
                    content.setLeading(LINE_HEIGHT);

                    content.newLineAtOffset(
                            MARGIN, pageHeight - MARGIN - 40
                    );

                    int start = pageNumber * linesPerPage;

                    int end = Math.min(
                            start + linesPerPage, lines.size()
                    );

                    for (int i = start; i < end; i++) {
                        content.showText(lines.get(i));
                        content.newLine();
                    }

                    content.endText();

                    // Page footer
                    content.setNonStrokingColor(100, 100, 100);

                    content.beginText();
                    content.setFont(regularFont, 9);
                    content.newLineAtOffset(MARGIN, 30);

                    content.showText(
                            "History in a Glimpse | Page "
                                    + (pageNumber + 1)
                                    + " of " + totalPages
                    );

                    content.endText();
                }
            }

            document.getDocumentInformation()
                    .setTitle("History in a Glimpse Report");

            document.getDocumentInformation()
                    .setCreator("History in a Glimpse");

            document.save(file);
        }
    }

    // Wrap long report lines to fit within the PDF page.
    private static List<String> wrapText(
            String report,
            PDType1Font font,
            float maxWidth) throws IOException {

        List<String> lines = new ArrayList<>();

        for (String paragraph : report.split("\\R", -1)) {

            String safeParagraph = sanitizeText(paragraph, font);

            if (safeParagraph.isBlank()) {
                lines.add("");
                continue;
            }

            StringBuilder currentLine = new StringBuilder();

            for (String word : safeParagraph.split("\\s+")) {

                String candidate = currentLine.length() == 0
                        ? word
                        : currentLine + " " + word;

                float width = font.getStringWidth(candidate)
                        / 1000 * FONT_SIZE;

                if (width <= maxWidth) {

                    currentLine.setLength(0);
                    currentLine.append(candidate);

                } else {

                    if (currentLine.length() > 0) {
                        lines.add(currentLine.toString());
                        currentLine.setLength(0);
                    }

                    // Split exceptionally long words or URLs.
                    for (int i = 0; i < word.length(); i++) {

                        char character = word.charAt(i);

                        String next = currentLine.toString()
                                + character;

                        float nextWidth = font.getStringWidth(next)
                                / 1000 * FONT_SIZE;

                        if (nextWidth > maxWidth
                                && currentLine.length() > 0) {

                            lines.add(currentLine.toString());
                            currentLine.setLength(0);
                        }

                        currentLine.append(character);
                    }
                }
            }

            if (currentLine.length() > 0) {
                lines.add(currentLine.toString());
            }
        }

        return lines;
    }

    // Prevent unsupported characters from causing PDF export errors.
    private static String sanitizeText(
            String text, PDType1Font font) throws IOException {

        StringBuilder result = new StringBuilder();

        for (int offset = 0; offset < text.length();) {

            int codePoint = text.codePointAt(offset);
            offset += Character.charCount(codePoint);

            String character = new String(
                    Character.toChars(codePoint)
            );

            if (Character.isWhitespace(codePoint)) {
                result.append(' ');
                continue;
            }

            try {
                font.getStringWidth(character);
                result.append(character);

            } catch (IllegalArgumentException exception) {
                result.append('?');
            }
        }

        return result.toString();
    }
}