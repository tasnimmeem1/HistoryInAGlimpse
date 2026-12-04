package org.example.historyinaglimpse;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.layout.VBox;

/** Displays the catalog overview alongside specialized historical scenes. */
final class HistoricalOverview {
    static ScrollPane create(String title, String date, String description) {
        Label heading = new Label(title);
        heading.setWrapText(true);
        heading.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #4e3329;");

        Label historicalDate = new Label(date);
        historicalDate.setWrapText(true);
        historicalDate.setStyle("-fx-font-size: 16px; -fx-text-fill: #806347;");

        Label overviewTitle = new Label("Historical Overview");
        overviewTitle.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: #4e3329;");

        Label overview = new Label(description == null || description.isBlank()
                ? "No historical overview is available for this event."
                : description);
        overview.setWrapText(true);
        overview.setMaxWidth(Double.MAX_VALUE);
        overview.setStyle("-fx-font-size: 16px; -fx-text-fill: #4e3329;");

        VBox content = new VBox(18, heading, historicalDate, new Separator(), overviewTitle, overview);
        content.setPadding(new Insets(25));
        content.setStyle("-fx-background-color: #f4ead3;");

        ScrollPane scroll = new ScrollPane(content);
        scroll.setId("historical-overview");
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #f4ead3;");
        return scroll;
    }

    private HistoricalOverview() { }
}
