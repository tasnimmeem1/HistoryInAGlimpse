package org.example.historyinaglimpse;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;

/** Shared bookmark action for historical timeline entries. */
final class HistoryActions {

    private HistoryActions() {
    }

    static Button saveButton(String title, int year, Label status) {

        Button save = new Button("Save to history");
        boolean canSave = Session.allows(Role.USER);

        save.setDisable(!canSave);

        if (!canSave) {
            save.setTooltip(new Tooltip(
                    "Sign in with a user account to save history."
            ));
            return save;
        }

        save.setOnAction(event -> {

            save.setDisable(true);
            status.setText("Saving to your saved history...");

            Session.async(() -> Session.listHistoricalRecords()
                            .stream()
                            .filter(record -> record.year() == year
                                    && record.title().equalsIgnoreCase(title))
                            .findFirst()
                            .map(record -> Session.saveSelection(record.id()))
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "This timeline entry is not in the saved-history catalog yet."
                            )),

                    saved -> {
                        save.setDisable(false);
                        save.setText("Saved");
                        status.setText("Saved to your saved history.");
                    },

                    error -> {
                        save.setDisable(false);
                    status.setText("Could not save this record. Please try again.");
                    }
            );
        });

        return save;
    }
}
