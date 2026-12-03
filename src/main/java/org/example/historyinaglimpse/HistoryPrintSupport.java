package org.example.historyinaglimpse;

import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Shared pagination and printing for historical records and reports. */
final class HistoryPrintSupport {
    private static final double SIDE_MARGIN = 36;
    private static final double TOP_MARGIN = 30;
    private static final double BOTTOM_MARGIN = 24;
    private static final double TITLE_SIZE = 20;
    private static final double BODY_SIZE = 11;
    private static final double LINE_SPACING = 1.4;

    static void print(Window owner, String title, String date, String content, Consumer<String> status) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            status.accept("No printer is available.");
            return;
        }
        if (!job.showPrintDialog(owner)) {
            status.accept("Printing canceled.");
            return;
        }

        try {
            PageLayout layout = job.getJobSettings().getPageLayout();
            List<Pane> pages = pages(title, date, content, layout.getPrintableWidth(), layout.getPrintableHeight());
            for (Pane page : pages) {
                if (!job.printPage(layout, page)) {
                    job.cancelJob();
                    status.accept("The printer could not print the document.");
                    return;
                }
            }
            if (job.endJob()) status.accept("Sent to printer.");
            else status.accept("The printer could not finish the document.");
        } catch (RuntimeException ex) {
            job.cancelJob();
            String message = ex.getMessage();
            status.accept("Could not print: " + (message == null || message.isBlank()
                    ? ex.getClass().getSimpleName() : message));
        }
    }

    private static List<Pane> pages(String title, String date, String content, double width, double height) {
        Font titleFont = Font.font("Serif", FontWeight.BOLD, TITLE_SIZE);
        Font dateFont = Font.font("Serif", 11);
        Font bodyFont = Font.font("Serif", BODY_SIZE);
        double textWidth = Math.max(1, width - SIDE_MARGIN * 2);
        List<String> titleLines = wrap(title == null ? "" : title, titleFont, textWidth);
        List<String> dateLines = wrap(date == null ? "" : date, dateFont, textWidth);
        List<String> bodyLines = wrap(content == null ? "" : content, bodyFont, textWidth);
        double bodyTop = TOP_MARGIN + titleLines.size() * TITLE_SIZE * LINE_SPACING
                + dateLines.size() * 14 + 24;
        int linesPerPage = Math.max(1, (int) Math.floor((height - BOTTOM_MARGIN - bodyTop) / (BODY_SIZE * LINE_SPACING)));
        int pageCount = Math.max(1, (bodyLines.size() + linesPerPage - 1) / linesPerPage);
        List<Pane> pages = new ArrayList<>(pageCount);

        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {
            Pane page = new Pane();
            page.setPrefSize(width, height);
            page.setMinSize(width, height);
            page.setMaxSize(width, height);
            double y = TOP_MARGIN;
            for (String line : titleLines) {
                addText(page, line, SIDE_MARGIN, y + TITLE_SIZE, titleFont);
                y += TITLE_SIZE * LINE_SPACING;
            }
            for (String line : dateLines) {
                addText(page, line, SIDE_MARGIN, y + 11, dateFont);
                y += 14;
            }
            double ruleY = y + 6;
            Line rule = new Line(SIDE_MARGIN, ruleY, width - SIDE_MARGIN, ruleY);
            rule.setStroke(Color.GRAY);
            page.getChildren().add(rule);

            int firstLine = pageIndex * linesPerPage;
            int lastLine = Math.min(bodyLines.size(), firstLine + linesPerPage);
            y = bodyTop;
            for (int lineIndex = firstLine; lineIndex < lastLine; lineIndex++) {
                addText(page, bodyLines.get(lineIndex), SIDE_MARGIN, y + BODY_SIZE, bodyFont);
                y += BODY_SIZE * LINE_SPACING;
            }
            addText(page, (pageIndex + 1) + " / " + pageCount, width - SIDE_MARGIN - 36,
                    height - BOTTOM_MARGIN, Font.font("Serif", 9));
            pages.add(page);
        }
        return pages;
    }

    private static List<String> wrap(String value, Font font, double width) {
        List<String> lines = new ArrayList<>();
        Text measure = new Text();
        measure.setFont(font);
        for (String paragraph : value.split("\\R", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
                continue;
            }
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split("\\s+")) {
                if (line.length() > 0 && textWidth(measure, line + " " + word) <= width) {
                    line.append(' ').append(word);
                } else if (line.length() == 0 && textWidth(measure, word) <= width) {
                    line.append(word);
                } else {
                    if (line.length() > 0) lines.add(line.toString());
                    line.setLength(0);
                    for (int offset = 0; offset < word.length();) {
                        int end = offset + 1;
                        while (end <= word.length() && textWidth(measure, word.substring(offset, end)) <= width) end++;
                        end = Math.max(offset + 1, end - 1);
                        if (end < word.length()) lines.add(word.substring(offset, end));
                        else line.append(word, offset, end);
                        offset = end;
                    }
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }

    private static double textWidth(Text measure, String value) {
        measure.setText(value);
        return measure.getLayoutBounds().getWidth();
    }

    private static void addText(Pane page, String value, double x, double baseline, Font font) {
        Text text = new Text(value);
        text.setX(x);
        text.setY(baseline);
        text.setFont(font);
        text.setFill(Color.BLACK);
        page.getChildren().add(text);
    }

    private HistoryPrintSupport() {}
}
