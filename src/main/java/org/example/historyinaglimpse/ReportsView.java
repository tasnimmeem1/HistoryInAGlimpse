package org.example.historyinaglimpse;

import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class ReportsView extends StackPane {

    private static final String PERIOD = "By historical period";
    private static final String CIVILIZATION = "By civilization";
    private static final String CONTRIBUTION = "By contribution";

    private final ComboBox<String> reportType = new ComboBox<>();
    private final ComboBox<String> period = new ComboBox<>();
    private final TextField keyword = new TextField();
    private final CheckBox savedOnly = new CheckBox("Saved records only");

    private final TextArea preview = new TextArea();
    private final Label status = new Label();

    private final Button generate = new Button("Generate Report");
    private final Button exportPdf = new Button("Export PDF");
    private final Button exportTxt = new Button("Export TXT");
    private final Button printReport = new Button("Print Report");

    public ReportsView(Runnable onBack) {

        getStyleClass().add("form-page");

        // Navigation
        Button back = new Button("Back to Saved History");
        back.setOnAction(e -> onBack.run());

        // Page heading
        Label heading = new Label("Historical Reports");
        heading.getStyleClass().add("form-title");

        Label hint = new Label(
                "Generate, preview, and export reports based on historical "
                        + "periods, civilizations, or shared contributions."
        );

        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);

        // Report type selection
        reportType.getItems().setAll(
                PERIOD, CIVILIZATION, CONTRIBUTION
        );

        reportType.setValue(PERIOD);
        reportType.setMaxWidth(Double.MAX_VALUE);

        // Historical period selection
        period.getItems().setAll(
                "All periods",
                "Prehistory",
                "Ancient History",
                "Medieval History",
                "Early Modern History",
                "Modern History"
        );

        period.setValue("All periods");
        period.setMaxWidth(Double.MAX_VALUE);

        keyword.setMaxWidth(Double.MAX_VALUE);

        reportType.setOnAction(e -> updateFilters());

        // Generate report button
        generate.setOnAction(e -> generateReport());
        generate.setMaxWidth(Double.MAX_VALUE);

        status.getStyleClass().add("form-hint");
        status.setWrapText(true);

        // Report preview
        Label previewHeading = new Label("Report Preview");
        previewHeading.getStyleClass().add("form-section");

        preview.setEditable(false);
        preview.setWrapText(true);
        preview.setPrefRowCount(20);

        preview.setPromptText(
                "Your generated report will appear here."
        );

        // Export buttons
        exportPdf.setDisable(true);
        exportTxt.setDisable(true);
        printReport.setDisable(true);

        exportPdf.setOnAction(e -> exportReport(true));
        exportTxt.setOnAction(e -> exportReport(false));
        printReport.setOnAction(e -> HistoryPrintSupport.print(
                getScene() == null ? null : getScene().getWindow(),
                "Historical Report",
                LocalDate.now().toString(),
                preview.getText(),
                status::setText
        ));

        exportPdf.setMaxWidth(Double.MAX_VALUE);
        exportTxt.setMaxWidth(Double.MAX_VALUE);
        printReport.setMaxWidth(Double.MAX_VALUE);

        HBox exportButtons = new HBox(
                12, printReport, exportPdf, exportTxt
        );

        HBox.setHgrow(printReport, Priority.ALWAYS);
        HBox.setHgrow(exportPdf, Priority.ALWAYS);
        HBox.setHgrow(exportTxt, Priority.ALWAYS);

        // Report controls
        VBox controls = new VBox(
                12,
                new Label("Report Type"),
                reportType,
                period,
                keyword,
                savedOnly,
                generate,
                status
        );

        controls.getStyleClass().add("form-card");

        // Main page layout
        VBox page = new VBox(
                16,
                back,
                heading,
                hint,
                controls,
                new Separator(),
                previewHeading,
                preview,
                exportButtons
        );

        page.setPadding(new Insets(20));
        page.setMaxWidth(920);

        ScrollPane scroll = new ScrollPane(page);

        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.NEVER
        );

        getChildren().setAll(scroll);

        // Enable export only when a report is available.
        preview.textProperty().addListener(
                (obs, oldValue, newValue) -> {

                    boolean empty = newValue == null
                            || newValue.isBlank();

                    exportPdf.setDisable(empty);
                    exportTxt.setDisable(empty);
                    printReport.setDisable(empty);
                }
        );

        // Clear outdated reports when filters change.
        period.valueProperty().addListener(
                (obs, oldValue, newValue) -> clearPreview()
        );

        keyword.textProperty().addListener(
                (obs, oldValue, newValue) -> clearPreview()
        );

        savedOnly.selectedProperty().addListener(
                (obs, oldValue, newValue) -> clearPreview()
        );

        updateFilters();
    }

    // Clear the previous report and status message.
    private void clearPreview() {

        preview.clear();
        status.setText("");
    }

    // Display the appropriate filters for each report type.
    private void updateFilters() {

        String type = reportType.getValue();

        boolean isPeriod = PERIOD.equals(type);
        boolean isContribution = CONTRIBUTION.equals(type);

        period.setVisible(isPeriod);
        period.setManaged(isPeriod);

        keyword.setVisible(!isPeriod);
        keyword.setManaged(!isPeriod);

        savedOnly.setVisible(!isContribution);
        savedOnly.setManaged(!isContribution);

        keyword.clear();

        if (isContribution) {

            keyword.setPromptText(
                    "Enter a title, author, or tag (optional)"
            );

        } else {

            keyword.setPromptText(
                    "Enter a civilization, e.g. Egypt or Maya"
            );
        }

        clearPreview();
    }

    // Generate a report using the selected filters.
    private void generateReport() {

        String type = reportType.getValue();
        String selectedPeriod = period.getValue();

        String search = keyword.getText()
                .strip()
                .toLowerCase(Locale.ROOT);

        boolean onlySaved = savedOnly.isSelected();

        String preparedBy = Session.displayName();

        if (CIVILIZATION.equals(type) && search.isBlank()) {

            status.setText(
                    "Please enter a civilization name."
            );

            return;
        }

        generate.setDisable(true);
        reportType.setDisable(true);
        period.setDisable(true);
        keyword.setDisable(true);
        savedOnly.setDisable(true);

        preview.clear();

        status.setText("Generating report...");

        // Retrieve backend data asynchronously.
        Session.async(() -> {

            if (CONTRIBUTION.equals(type)) {

                return contributionReport(
                        search, preparedBy
                );
            }

            return historicalReport(
                    type,
                    selectedPeriod,
                    search,
                    onlySaved,
                    preparedBy
            );

        }, report -> {

            preview.setText(report);
            preview.positionCaret(0);

            status.setText(
                    "Report generated successfully."
            );

            enableControls();

        }, error -> {

            status.setText(
                    "Unable to generate report: " + error
            );

            enableControls();
        });
    }

    // Re-enable the controls after report generation.
    private void enableControls() {

        generate.setDisable(false);
        reportType.setDisable(false);
        period.setDisable(false);
        keyword.setDisable(false);
        savedOnly.setDisable(false);
    }

    // Generate historical period and civilization reports.
    private String historicalReport(
            String type,
            String selectedPeriod,
            String search,
            boolean onlySaved,
            String preparedBy) {

        List<Session.HistoricalRecord> records =
                Session.listHistoricalRecords();

        // Restrict the report to saved records when selected.
        if (onlySaved) {

            Set<String> savedIds =
                    Session.listSavedSelections()
                            .stream()
                            .map(Session.SavedSelection::recordId)
                            .collect(Collectors.toSet());

            records = records.stream()
                    .filter(record ->
                            savedIds.contains(record.id()))
                    .toList();
        }

        // Filter records by historical period.
        if (PERIOD.equals(type)) {

            records = records.stream()
                    .filter(record ->
                            matchesPeriod(
                                    record.year(),
                                    selectedPeriod
                            ))
                    .toList();

        } else {

            // Filter records by civilization keyword.
            records = records.stream()
                    .filter(record ->
                            (record.title() + " "
                                    + record.date() + " "
                                    + record.description())
                                    .toLowerCase(Locale.ROOT)
                                    .contains(search))
                    .toList();
        }

        // Sort records chronologically.
        records = records.stream()
                .sorted(Comparator.comparingInt(
                        Session.HistoricalRecord::year))
                .toList();

        String category = PERIOD.equals(type)
                ? selectedPeriod : search;

        StringBuilder report = new StringBuilder();

        report.append("HISTORY IN A GLIMPSE\n");
        report.append("HISTORICAL REPORT\n");
        report.append("========================================\n\n");

        report.append("Report Type: ")
                .append(type).append("\n");

        report.append("Category: ")
                .append(category).append("\n");

        report.append("Prepared By: ")
                .append(preparedBy).append("\n");

        report.append("Generated On: ")
                .append(LocalDate.now()).append("\n");

        report.append("Record Scope: ")
                .append(onlySaved
                        ? "Saved records"
                        : "All records")
                .append("\n");

        report.append("Total Records: ")
                .append(records.size()).append("\n\n");

        if (records.isEmpty()) {

            report.append(
                    "No matching historical records found.\n"
            );
        }

        int number = 1;

        for (Session.HistoricalRecord record : records) {

            report.append(number++).append(". ")
                    .append(record.title()).append("\n");

            report.append("Date: ")
                    .append(record.date()).append("\n\n");

            report.append(record.description())
                    .append("\n\n");

            if (record.source() != null
                    && !record.source().isBlank()) {

                report.append("Source: ")
                        .append(record.source()).append("\n");
            }

            report.append(
                    "----------------------------------------\n\n"
            );
        }

        return report.toString();
    }

    // Generate reports from shared user contributions.
    private String contributionReport(
            String search,
            String preparedBy) {

        List<Session.Story> stories = Session.listStories()
                .stream()
                .filter(story ->
                        search.isBlank()
                                || (story.title() + " "
                                + story.content() + " "
                                + story.tags() + " "
                                + story.authorUsername() + " "
                                + story.authorDisplayName())
                                .toLowerCase(Locale.ROOT)
                                .contains(search))
                .toList();

        StringBuilder report = new StringBuilder();

        report.append("HISTORY IN A GLIMPSE\n");
        report.append("CONTRIBUTION REPORT\n");
        report.append("========================================\n\n");

        report.append("Prepared By: ")
                .append(preparedBy).append("\n");

        report.append("Generated On: ")
                .append(LocalDate.now()).append("\n");

        report.append("Search: ")
                .append(search.isBlank()
                        ? "All contributions"
                        : search)
                .append("\n");

        report.append("Total Contributions: ")
                .append(stories.size()).append("\n\n");

        if (stories.isEmpty()) {

            report.append(
                    "No matching contributions found.\n"
            );
        }

        int number = 1;

        for (Session.Story story : stories) {

            report.append(number++).append(". ")
                    .append(story.title()).append("\n");

            report.append("Author: ")
                    .append(story.authorDisplayName())
                    .append("\n");

            report.append("Historical Date: ")
                    .append(story.historicalDate())
                    .append("\n");

            report.append("Location: ")
                    .append(story.placeName())
                    .append("\n");

            report.append("Tags: ")
                    .append(story.tags())
                    .append("\n\n");

            report.append(story.content())
                    .append("\n\n");

            report.append(
                    "----------------------------------------\n\n"
            );
        }

        return report.toString();
    }

    // Determine whether a year belongs to a historical period.
    private boolean matchesPeriod(
            int year,
            String selectedPeriod) {

        return switch (selectedPeriod) {

            case "Prehistory" ->
                    year < -3000;

            case "Ancient History" ->
                    year >= -3000 && year < 500;

            case "Medieval History" ->
                    year >= 500 && year < 1500;

            case "Early Modern History" ->
                    year >= 1500 && year < 1800;

            case "Modern History" ->
                    year >= 1800;

            default -> true;
        };
    }

    // Export the generated report as a PDF or TXT file.
    private void exportReport(boolean pdf) {

        String report = preview.getText();

        if (report == null || report.isBlank()) {

            status.setText(
                    "Please generate a report first."
            );

            return;
        }

        FileChooser chooser = new FileChooser();

        chooser.setTitle(
                pdf ? "Export PDF Report"
                        : "Export Text Report"
        );

        String extension = pdf ? ".pdf" : ".txt";

        chooser.setInitialFileName(
                "History_Report_"
                        + LocalDate.now()
                        + extension
        );

        if (pdf) {

            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter(
                            "PDF Documents", "*.pdf"
                    )
            );

        } else {

            chooser.getExtensionFilters().add(
                    new FileChooser.ExtensionFilter(
                            "Text Documents", "*.txt"
                    )
            );
        }

        File file = chooser.showSaveDialog(
                getScene().getWindow()
        );

        // Return if the user cancels the export.
        if (file == null) {
            return;
        }

        // Ensure the selected file has the correct extension.
        if (!file.getName()
                .toLowerCase(Locale.ROOT)
                .endsWith(extension)) {

            file = new File(
                    file.getAbsolutePath() + extension
            );

            if (file.exists()) {

                Alert confirm = new Alert(
                        Alert.AlertType.CONFIRMATION
                );

                confirm.setTitle("Replace Existing File");
                confirm.setHeaderText(
                        "A file with this name already exists."
                );

                confirm.setContentText(
                        "Do you want to replace " + file.getName() + "?"
                );

                if (confirm.showAndWait()
                        .orElse(ButtonType.CANCEL)
                        != ButtonType.OK) {

                    return;
                }
            }
        }

        try {

            if (pdf) {

                ReportExporter.exportPdf(report, file);

            } else {

                ReportExporter.exportText(report, file);
            }

            status.setText(
                    "Report exported successfully: "
                            + file.getName()
            );

            Alert alert = new Alert(
                    Alert.AlertType.INFORMATION
            );

            alert.setTitle("Export Successful");

            alert.setHeaderText(
                    "Your report has been exported."
            );

            alert.setContentText(
                    file.getAbsolutePath()
            );

            alert.showAndWait();

        } catch (IOException | RuntimeException exception) {

            status.setText(
                    "Unable to export report."
            );

            Alert alert = new Alert(
                    Alert.AlertType.ERROR
            );

            alert.setTitle("Export Failed");

            alert.setHeaderText(
                    "The report could not be saved."
            );

            alert.setContentText(
                    exception.getMessage()
            );

            alert.showAndWait();
        }
    }
}
