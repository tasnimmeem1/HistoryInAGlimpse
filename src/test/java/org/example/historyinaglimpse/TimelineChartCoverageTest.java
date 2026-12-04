package org.example.historyinaglimpse;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TimelineChartCoverageTest {
    @Test
    void everyCatalogEventHasAVisibleRibbonOrStoneAgeCard() throws Exception {
        Set<Integer> represented = new HashSet<>();
        try (var source = getClass().getResourceAsStream("/chart-layout.tsv")) {
            assertTrue(source != null, "Chart layout resource must exist");
            try (var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\\t", -1);
                    assertFalse(fields[0].equals("TIMELINE_EVENT"),
                            "Standalone timeline cards without ribbons should be removed");
                    if (fields[0].equals("HOTSPOT")) represented.add(Integer.parseInt(fields[1]));
                    if (fields[0].equals("PATH") && fields.length > 5)
                        represented.add(Integer.parseInt(fields[5]));
                }
            }
        }

        for (int index = 0; index < EventCatalog.EVENTS.size(); index++)
            assertTrue(represented.contains(index), "Missing chart marker for " + EventCatalog.EVENTS.get(index).title());
    }

    @Test
    void timelineYearPositionsFollowTheNonlinearRuler() {
        assertTrue(Math.abs(RecreatedChart.xForYear(-4000) - 1040) < 1);
        assertTrue(RecreatedChart.xForYear(-3000) < RecreatedChart.xForYear(-2000));
        assertTrue(RecreatedChart.xForYear(-100) < RecreatedChart.xForYear(100));
        assertTrue(RecreatedChart.xForYear(1900) < RecreatedChart.xForYear(2026));
    }

    @Test
    void onlyTheThreeStoneAgeStandaloneCardsRemain() {
        assertTrue(EventCatalog.EVENTS.stream().anyMatch(event -> event.title().equals("Stone Age life")));
        assertTrue(EventCatalog.EVENTS.stream().anyMatch(event -> event.title().equals("Stone tools")));
        assertTrue(EventCatalog.EVENTS.stream().anyMatch(event -> event.title().equals("Early farming in the Levant")));
        assertFalse(EventCatalog.EVENTS.stream().anyMatch(event -> event.title().equals("Early Mesopotamian writing")));
        assertFalse(EventCatalog.EVENTS.stream().anyMatch(event -> event.title().equals("Laws of Hammurabi")));
        assertFalse(EventCatalog.EVENTS.stream().anyMatch(event -> event.title().equals("Hattusha becomes the Hittite capital")));
    }

    @Test
    void submittedStoriesDoNotShiftRibbonIndexes() {
        int fixedCount = EventCatalog.EVENTS.size();
        Session.Story story = new Session.Story(-42L, "author", "Author", "Shared timeline story",
                "A contribution", "timeline, shared", "1200 BCE", "Ur", null, null, false,
                "GLOBAL", "2026-12-03T00:00:00Z", "2026-12-03T00:00:00Z");
        try {
            EventCatalog.syncStories(List.of(story));
            assertTrue(EventCatalog.EVENTS.size() == fixedCount + 1);
            assertTrue(EventCatalog.EVENTS.get(fixedCount).storyId().equals(-42L));
            assertTrue(TimelineSearch.matches(EventCatalog.EVENTS.get(fixedCount), "shared timeline"));
        } finally {
            EventCatalog.syncStories(List.of());
        }
    }

    @Test
    void everyTimelineEventHasAHistoricalDescription() {
        for (HistoricalEvent event : EventCatalog.EVENTS)
            assertTrue(event.description() != null && !event.description().isBlank(),
                    "Missing historical description for " + event.title());
    }

    @Test
    void everyAssignedSceneImageExists() {
        for (HistoricalEvent event : EventCatalog.EVENTS) {
            if (!event.illustrationSheet().isBlank())
                assertTrue(getClass().getResource("/images/" + event.illustrationSheet()) != null,
                        "Missing scene image for " + event.title() + ": " + event.illustrationSheet());
        }
    }
}
