package org.example.historyinaglimpse;
record HistoricalEvent(String title, int year, int lane, String description, String source,
                       String displayDate, String illustrationSheet, int illustrationCell,
                       Long storyId, String storyScope, String storyAuthor, String storyTags,
                       String placeName, Double latitude, Double longitude, boolean hasImage) {
    HistoricalEvent(String title, int year, int lane, String description, String source) {
        this(title, year, lane, description, source, null, "historical-vignettes.png", -1,
                null, null, null, null, null, null, null, false);
    }
    HistoricalEvent(String title, int year, int lane, String description, String source,
                    String displayDate, String illustrationSheet, int illustrationCell) {
        this(title, year, lane, description, source, displayDate, illustrationSheet, illustrationCell,
                null, null, null, null, null, null, null, false);
    }
    String date() {
        return displayDate != null ? displayDate : Math.abs(year) + (year < 0 ? " BCE" : " CE");
    }
}
