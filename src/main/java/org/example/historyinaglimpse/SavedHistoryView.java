package org.example.historyinaglimpse;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.awt.Desktop;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Searches the historical catalog, manages saved selections,
 * and provides access to historical reports.
 */
public final class SavedHistoryView extends StackPane {

    private static final String ALL = "All records";
    private static final String SAVED = "Saved only";
    private static final String UNSAVED = "Not saved";

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern(
                    "MMM d, yyyy 'at' h:mm a",
                    Locale.getDefault()
            );

    private final TextField search = new TextField();
    private final ComboBox<String> filter = new ComboBox<>();

    private final Label status = new Label();
    private final Label detailStatus = new Label();
    private final Label summary = new Label();

    private final VBox entries = new VBox(12);
    private final ScrollPane listPage;

    private final Button reports = new Button("Generate Reports");
    private final Button refresh = new Button("Refresh");

    private List<Session.HistoricalRecord> records = List.of();

    private final Set<String> savedIds = new HashSet<>();
    private final Map<String, String> savedAt = new HashMap<>();

    private Session.HistoricalRecord activeDetail;

    private boolean busy = false;
    private boolean savedSelectionsLoadFailed;

    public SavedHistoryView() {

        getStyleClass().add("form-page");

        // Search historical records.
        search.setId("history-search");

        search.setPromptText(
                "Search title, date, or description"
        );

        search.textProperty().addListener(
                (o, oldValue, newValue) -> render()
        );

        // Filter saved and unsaved records.
        filter.setId("history-saved-filter");
        filter.getItems().setAll(ALL, SAVED, UNSAVED);
        filter.setValue(ALL);
        filter.setMaxWidth(Double.MAX_VALUE);

        filter.setOnAction(e -> render());

        configureStatus(status);
        configureStatus(detailStatus);

        // Page heading
        Label heading = new Label("Saved History & Reports");
        heading.getStyleClass().add("form-title");

        Label hint = new Label(
                "Explore historical records, manage your bookmarks, "
                        + "and generate personalized historical reports."
        );

        hint.getStyleClass().add("form-hint");
        hint.setWrapText(true);

        // Reporting navigation
        reports.setId("history-reports-button");
        reports.setOnAction(e -> showReports());

        // Refresh records and saved selections from the backend.
        refresh.setOnAction(e -> load());

        Button viewSaved = new Button("My Saved Records");

        viewSaved.setOnAction(e -> {
            search.clear();
            filter.setValue(SAVED);
            render();
        });

        HBox actions = new HBox(
                10, viewSaved, reports, refresh
        );

        // Display the total number of records and bookmarks.
        summary.getStyleClass().add("form-hint");
        summary.setWrapText(true);

        HBox controls = new HBox(10, search, filter);

        HBox.setHgrow(search, Priority.ALWAYS);
        HBox.setHgrow(filter, Priority.ALWAYS);

        VBox page = new VBox(
                16,
                heading,
                hint,
                actions,
                summary,
                controls,
                status,
                new Separator(),
                entries
        );

        page.setPadding(new Insets(10));
        page.setMaxWidth(920);

        listPage = new ScrollPane(page);

        listPage.setFitToWidth(true);

        listPage.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.NEVER
        );

        getChildren().setAll(listPage);

        load();
    }

    // Configure separate status labels for list and detail pages.
    private void configureStatus(Label label) {

        label.setWrapText(true);
        label.getStyleClass().add("form-hint");

        label.managedProperty().bind(
                label.textProperty().isNotEmpty()
        );

        label.visibleProperty().bind(
                label.managedProperty()
        );
    }

    // Retrieve historical records and saved selections.
    private void load() {

        if (busy) {
            return;
        }

        setBusy(true);

        showMessage(
                status,
                "Loading historical records and saved selections..."
        );

        Session.async(
                this::loadData,

                data -> {

                    if (data.catalogError() == null) {
                        records = data.records();
                    }

                    if (data.selectionError() == null) {
                        savedSelectionsLoadFailed = false;
                        savedIds.clear();
                        savedAt.clear();

                        data.selections().forEach(selection -> {

                            savedIds.add(selection.recordId());

                            savedAt.put(
                                    selection.recordId(),
                                    selection.savedAt()
                            );
                        });
                    } else {
                        savedSelectionsLoadFailed = true;
                    }

                    String errors = String.join(" ",
                            withErrorPrefix(
                                    data.catalogError(),
                                    "Could not load historical records"
                            ),
                            withErrorPrefix(
                                    data.selectionError(),
                                    "Could not load saved selections"
                            )
                    ).strip();

                    if (errors.isBlank()) {
                        status.setText("");
                    } else {
                        showError(status, errors);
                    }

                    setBusy(false);
                    render();
                },

                error -> {

                    setBusy(false);

                    showError(status, "Could not save this record. Please try again.");

                    render();
                }
        );
    }

    private static String withErrorPrefix(String error, String prefix) {

        if (error == null || error.isBlank()) {
            return "";
        }

        return error.toLowerCase(Locale.ROOT)
                .contains(prefix.toLowerCase(Locale.ROOT))
                ? error
                : prefix + ": " + error;
    }

    /** Load each source independently so a Supabase error does not hide the catalog. */
    private Data loadData() {

        List<Session.HistoricalRecord> loadedRecords = List.of();
        List<Session.SavedSelection> selections = null;
        String catalogError = null;
        String selectionError = null;

        try {
            loadedRecords = Session.listHistoricalRecords();
        } catch (RuntimeException error) {
            catalogError = "Historical records are unavailable right now. Please try again later.";
        }

        try {
            selections = Session.listSavedSelections();
        } catch (RuntimeException error) {
            selectionError = "Saved records are temporarily unavailable. Please try again.";
        }

        return new Data(
                loadedRecords,
                selections,
                catalogError,
                selectionError
        );
    }

    // Update controls while a backend operation is running.
    private void setBusy(boolean value) {

        busy = value;

        reports.setDisable(value);
        refresh.setDisable(value);
    }

    // Open the historical reporting interface.
    private void showReports() {

        if (busy) {
            return;
        }

        activeDetail = null;

        getChildren().setAll(
                new ReportsView(this::showList)
        );
    }

    // Update the historical records displayed on the page.
    private void render() {

        if (entries == null) {
            return;
        }

        entries.getChildren().clear();

        String query = search.getText() == null
                ? ""
                : search.getText()
                .strip()
                .toLowerCase(Locale.ROOT);

        String selectedFilter = filter.getValue();

        List<Session.HistoricalRecord> matches =
                records.stream()

                        .filter(record ->
                                query.isEmpty()
                                        || searchable(record)
                                        .contains(query))

                        .filter(record ->
                                !SAVED.equals(selectedFilter)
                                        || savedIds.contains(record.id()))

                        .filter(record ->
                                !UNSAVED.equals(selectedFilter)
                                        || !savedIds.contains(record.id()))

                        .toList();

        summary.setText(
                "Total records: " + records.size()
                        + "  |  Saved records: " + savedIds.size()
                        + "  |  Showing: " + matches.size()
        );

        if (matches.isEmpty()) {

            String message;

            if (busy && records.isEmpty()) {

                message = "Loading historical records...";

            } else if (records.isEmpty()) {

                message = "The historical-record catalog is empty "
                        + "or could not be loaded.";

            } else if (SAVED.equals(selectedFilter)
                    && savedSelectionsLoadFailed) {

                message = "Saved records could not be retrieved. "
                        + "Check the error message above and refresh.";

            } else if (SAVED.equals(selectedFilter)
                    && savedIds.isEmpty()) {

                message = "You have no saved records yet. "
                        + "Save historical records to build your collection.";

            } else {

                message = "No records match these search "
                        + "and filter settings.";
            }

            entries.getChildren().add(note(message));

            return;
        }

        matches.forEach(record ->
                entries.getChildren().add(recordCard(record))
        );
    }

    // Create an individual historical record card.
    private VBox recordCard(
            Session.HistoricalRecord record) {

        Label title = new Label(record.title());

        title.getStyleClass().add("form-section");
        title.setWrapText(true);

        Label date = note(record.date());
        date.getStyleClass().add("form-hint");

        Label description = note(
                excerpt(record.description())
        );

        // Display the bookmark status.
        boolean saved = savedIds.contains(record.id());

        Label bookmarkStatus = note(
                savedSelectionsLoadFailed
                        ? "Bookmark status unavailable"
                        : saved ? "Bookmarked" : "Not bookmarked"
        );

        bookmarkStatus.getStyleClass().add(
                saved && !savedSelectionsLoadFailed
                        ? "form-notice"
                        : "form-hint"
        );

        Button detail = new Button("Details");

        detail.setOnAction(e -> showDetail(record));

        Button toggle = new Button(
                saved ? "Remove saved" : "Save record"
        );

        toggle.setDisable(busy);

        toggle.setOnAction(e -> toggleSaved(record));

        Button print = new Button("Print");
        print.setOnAction(e -> printRecord(record, status));

        VBox card = new VBox(
                8,
                title,
                date,
                bookmarkStatus,
                description,
                new HBox(8, detail, toggle, print)
        );

        card.getStyleClass().add("form-card");
        card.setMaxWidth(860);

        return card;
    }

    // Display the full details of a historical record.
    private void showDetail(
            Session.HistoricalRecord record) {

        activeDetail = record;

        Label title = new Label(record.title());

        title.getStyleClass().add("form-title");
        title.setWrapText(true);

        Label date = note(
                record.date()
                        + (savedAt.containsKey(record.id())
                        ? " · Saved "
                        + formatTimestamp(savedAt.get(record.id()))
                        : "")
        );

        date.getStyleClass().add("form-hint");

        VBox card = new VBox(
                14,
                title,
                date,
                new Separator(),
                note(record.description())
        );

        card.getStyleClass().add("form-card");
        card.setMaxWidth(860);

        // Preserve access to the original historical source.
        if (record.source() != null
                && !record.source().isBlank()) {

            Hyperlink source = new Hyperlink(
                    "Open historical source"
            );

            source.setOnAction(
                    e -> openSource(record.source())
            );

            card.getChildren().add(source);
        }

        Button back = new Button("← All records");

        back.setOnAction(e -> showList());

        Button toggle = new Button(
                savedIds.contains(record.id())
                        ? "Remove saved"
                        : "Save record"
        );

        toggle.setDisable(busy);

        toggle.setOnAction(e -> toggleSaved(record));

        Button print = new Button("Print");
        print.setOnAction(e -> printRecord(record, detailStatus));

        // Detach the detail status label before rebuilding the page.
        if (detailStatus.getParent() instanceof VBox parent) {
            parent.getChildren().remove(detailStatus);
        }

        VBox page = new VBox(
                16,
                new HBox(8, back, toggle, print),
                detailStatus,
                card
        );

        page.setPadding(new Insets(10));
        page.setMaxWidth(920);

        showPage(page);
    }

    private void printRecord(
            Session.HistoricalRecord record,
            Label message) {

        String printableText = record.description();

        if (record.source() != null && !record.source().isBlank()) {
            printableText += "\n\nSource: " + record.source();
        }

        HistoryPrintSupport.print(
                getScene() == null ? null : getScene().getWindow(),
                record.title(),
                record.date(),
                printableText,
                message::setText
        );
    }

    // Return to the historical records and bookmarks.
    private void showList() {

        activeDetail = null;

        detailStatus.setText("");

        getChildren().setAll(listPage);

        render();
    }

    // Save or remove a historical record through the backend.
    private void toggleSaved(
            Session.HistoricalRecord record) {

        // Prevent overlapping save and remove requests.
        if (busy) {
            return;
        }

        boolean remove = savedIds.contains(record.id());

        setBusy(true);

        String message = remove
                ? "Removing saved record..."
                : "Saving record...";

        showMessage(status, message);
        showMessage(detailStatus, message);

        refreshCurrentView();

        Session.async(

                () -> {

                    if (remove) {

                        Session.removeSelection(record.id());

                        return null;
                    }

                    return Session.saveSelection(record.id());
                },

                selection -> {

                    String result;

                    if (remove) {

                        savedIds.remove(record.id());
                        savedAt.remove(record.id());

                        result = "Removed from saved history.";

                    } else {

                        savedIds.add(record.id());

                        savedAt.put(
                                record.id(),
                                selection.savedAt()
                        );

                        result = "Saved to your history.";
                    }

                    showNotice(status, result);
                    showNotice(detailStatus, result);

                    savedSelectionsLoadFailed = false;
                    setBusy(false);

                    refreshCurrentView();
                },

                error -> {

            showError(status, "Could not save this record. Please try again.");
            showError(detailStatus, "Could not save this record. Please try again.");

                    setBusy(false);

                    refreshCurrentView();
                }
        );
    }

    // Refresh the current page without unexpectedly changing navigation.
    private void refreshCurrentView() {

        render();

        if (activeDetail != null) {

            showDetail(activeDetail);
        }
    }

    // Open a historical source in the default web browser.
    private void openSource(String source) {

        Label currentStatus = activeDetail == null
                ? status
                : detailStatus;

        try {

            if (Desktop.isDesktopSupported()) {

                Desktop.getDesktop().browse(
                        URI.create(source)
                );

            } else {

                showError(
                        currentStatus,
                        "This device cannot open web links."
                );
            }

        } catch (Exception ex) {

            showError(
                    currentStatus,
                    "Could not open the historical source: "
                            + ex.getMessage()
            );
        }
    }

    // Display a scrollable page.
    private void showPage(javafx.scene.Node page) {

        ScrollPane scroll = new ScrollPane(page);

        scroll.setFitToWidth(true);

        scroll.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.NEVER
        );

        getChildren().setAll(scroll);
    }

    // Combine searchable historical record fields.
    private static String searchable(
            Session.HistoricalRecord record) {

        return (
                record.title() + " "
                        + record.date() + " "
                        + record.description()
        ).toLowerCase(Locale.ROOT);
    }

    // Shorten long descriptions for record cards.
    private static String excerpt(String value) {

        String text = value == null
                ? ""
                : value.strip();

        return text.length() <= 260
                ? text
                : text.substring(0, 257)
                .stripTrailing() + "…";
    }

    // Format the date when a record was bookmarked.
    private static String formatTimestamp(String value) {

        if (value == null || value.isBlank()) {

            return "Unknown date";
        }

        try {

            return DATE.withZone(
                    ZoneId.systemDefault()
            ).format(Instant.parse(value));

        } catch (RuntimeException ignored) {

            return value;
        }
    }

    // Create a reusable text label.
    private static Label note(String text) {

        Label label = new Label(
                text == null ? "" : text
        );

        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);

        return label;
    }

    // Display an informational message.
    private static void showMessage(
            Label label, String text) {

        label.getStyleClass().setAll(
                "label", "form-hint"
        );

        label.setText(text);
    }

    // Display an error message.
    private static void showError(
            Label label, String text) {

        label.getStyleClass().setAll(
                "label", "form-error"
        );

        label.setText(text);
    }

    // Display a successful operation message.
    private static void showNotice(
            Label label, String text) {

        label.getStyleClass().setAll(
                "label", "form-notice"
        );

        label.setText(text);
    }

    private record Data(
            List<Session.HistoricalRecord> records,
            List<Session.SavedSelection> selections,
            String catalogError,
            String selectionError) {
    }
}
