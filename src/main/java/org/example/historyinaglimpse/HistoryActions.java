package org.example.historyinaglimpse;

import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Actions shared by historical records shown in the timeline and library. */
final class HistoryActions {
    static Button saveButton(String title, int year, Label status) {
        Button save = new Button("Save to history");
        save.setOnAction(event -> {
            if (!Session.allows(Role.USER)) {
                status.setText("Sign in to save records to your history.");
                return;
            }

            save.setDisable(true);
            status.setText("Saving to your history…");
            Session.async(
                    () -> {
                        Session.HistoricalRecord record = Session.listHistoricalRecords().stream()
                                .filter(candidate -> candidate.title().equals(title)
                                        && candidate.year() == year)
                                .findFirst()
                                .orElseThrow(() -> new IllegalStateException(
                                        "This event is not available in the saved history catalog."));
                        return Session.saveSelection(record.id());
                    },
                    selection -> {
                        save.setDisable(false);
                        status.setText("Saved to your history.");
                    },
                    error -> {
                        save.setDisable(false);
                        status.setText(error);
                    });
        });
        return save;
    }

    private HistoryActions() { }
}
