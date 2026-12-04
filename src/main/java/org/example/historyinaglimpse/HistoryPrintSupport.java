package org.example.historyinaglimpse;

import javafx.geometry.Insets;
import javafx.print.PrinterJob;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Prints history text with a print dialog and readable page breaks. */
final class HistoryPrintSupport {

    private HistoryPrintSupport() {
    }

    static void print(
            Window owner,
            String title,
            String date,
            String text,
            Consumer<String> status) {

        PrinterJob job = PrinterJob.createPrinterJob();

        if (job == null) {
            status.accept("No printer is available.");
            return;
        }

        if (!job.showPrintDialog(owner)) {
            return;
        }

        double pageWidth = job.getJobSettings()
                .getPageLayout()
                .getPrintableWidth();

        double pageHeight = job.getJobSettings()
                .getPageLayout()
                .getPrintableHeight();

        int charactersPerLine = Math.max(
                34,
                (int) ((pageWidth - 56) / 6.2)
        );

        int linesPerPage = Math.max(
                18,
                (int) ((pageHeight - 120) / 14)
        );

        List<String> lines = wrap(text, charactersPerLine);

        int pageCount = Math.max(
                1,
                (lines.size() + linesPerPage - 1) / linesPerPage
        );

        for (int pageIndex = 0; pageIndex < pageCount; pageIndex++) {

            int start = pageIndex * linesPerPage;
            int end = Math.min(start + linesPerPage, lines.size());

            Label heading = new Label(title);
            heading.setFont(Font.font("Georgia", 16));
            heading.setWrapText(true);

            Label dateLabel = new Label(date == null ? "" : date);
            dateLabel.setFont(Font.font("Georgia", 10));

            Label body = new Label(String.join(
                    System.lineSeparator(), lines.subList(start, end)
            ));
            body.setFont(Font.font("Georgia", 10));
            body.setWrapText(true);
            body.setPrefWidth(pageWidth - 40);

            Label footer = new Label(
                    "History in a Glimpse · Page "
                            + (pageIndex + 1) + " of " + pageCount
            );
            footer.setFont(Font.font("Georgia", 9));

            VBox page = new VBox(10, heading, dateLabel, body, footer);
            page.setPadding(new Insets(16));
            page.setPrefWidth(pageWidth);
            page.setMaxWidth(pageWidth);

            if (!job.printPage(page)) {
                job.cancelJob();
                status.accept("The printer could not print the page.");
                return;
            }
        }

        status.accept(job.endJob()
                ? "Sent to the printer."
                : "The print job did not finish.");
    }

    private static List<String> wrap(String text, int width) {

        List<String> lines = new ArrayList<>();

        for (String paragraph : (text == null ? "" : text).split("\\R", -1)) {

            if (paragraph.isBlank()) {
                lines.add("");
                continue;
            }

            StringBuilder line = new StringBuilder();

            for (String word : paragraph.strip().split("\\s+")) {

                if (word.length() > width) {
                    if (line.length() > 0) {
                        lines.add(line.toString());
                        line.setLength(0);
                    }

                    for (int start = 0; start < word.length(); start += width) {
                        lines.add(word.substring(
                                start,
                                Math.min(start + width, word.length())
                        ));
                    }

                    continue;
                }

                int needed = line.length() == 0
                        ? word.length()
                        : line.length() + 1 + word.length();

                if (needed > width) {
                    lines.add(line.toString());
                    line.setLength(0);
                }

                if (line.length() > 0) {
                    line.append(' ');
                }

                line.append(word);
            }

            if (line.length() > 0) {
                lines.add(line.toString());
            }
        }

        return lines;
    }
}
