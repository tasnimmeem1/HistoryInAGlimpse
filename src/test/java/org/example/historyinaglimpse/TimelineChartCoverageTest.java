package org.example.historyinaglimpse;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class TimelineChartCoverageTest {
    @Test
    void everyCatalogEventHasAVisibleTimelineMarker() throws Exception {
        Set<Integer> represented = new HashSet<>();
        try (var source = getClass().getResourceAsStream("/chart-layout.tsv")) {
            assertTrue(source != null, "Chart layout resource must exist");
            try (var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\t", -1);
                    assertTrue(!(fields[0].equals("TEXT") && fields[fields.length - 1].equals("ADDITIONAL EVENTS")),
                            "The timeline must not render a separate additional-events section");
                    if (fields.length > 1 && (fields[0].equals("HOTSPOT") || fields[0].equals("TIMELINE_EVENT")))
                        represented.add(Integer.parseInt(fields[1]));
                }
            }
        }

        for (int index = 0; index < EventCatalog.EVENTS.size(); index++)
            assertTrue(represented.contains(index), "Missing timeline marker for " + EventCatalog.EVENTS.get(index).title());
    }

    @Test
    void timelineYearPositionsFollowTheNonlinearRuler() {
        assertTrue(Math.abs(RecreatedChart.xForYear(-4000) - 1040) < 1);
        assertTrue(RecreatedChart.xForYear(-3000) < RecreatedChart.xForYear(-2000));
        assertTrue(RecreatedChart.xForYear(-100) < RecreatedChart.xForYear(100));
        assertTrue(RecreatedChart.xForYear(1900) < RecreatedChart.xForYear(2026));
    }

    @Test
    void humanGenomeProjectCanBeFoundInTimelineSearch() {
        HistoricalEvent event = EventCatalog.EVENTS.stream()
                .filter(candidate -> candidate.title().equals("Human Genome Project completed"))
                .findFirst()
                .orElseThrow();
        assertTrue(TimelineSearch.matches(event, "Human Genome Project"));
    }

    @Test
    void additionalTimelineEventsKeepTheirChartPositions() {
        assertTrue(EventCatalog.EVENTS.get(11).title().equals("Stone Age life"));
        assertTrue(EventCatalog.EVENTS.get(12).title().equals("Stone tools"));
        assertTrue(EventCatalog.EVENTS.get(13).title().equals("Early farming in the Levant"));
        assertTrue(EventCatalog.EVENTS.get(14).title().equals("Sumerian cities"));
        assertTrue(EventCatalog.EVENTS.get(15).title().equals("Indus Valley civilization"));
        assertTrue(EventCatalog.EVENTS.get(16).title().equals("Classic Maya civilization"));
    }

    @Test
    void submittedStoriesDoNotShiftHistoricalChartIndexes() {
        List<HistoricalEvent> historicalEvents = EventCatalog.EVENTS.stream()
                .filter(event -> event.storyId() == null).toList();
        int fixedCount = historicalEvents.size();
        Session.Story story = new Session.Story(-42L, "author", "Author", "Shared timeline story",
                "A contribution", "timeline, shared", "1200 BCE", "Ur", null, null, false,
                "GLOBAL", "2026-12-03T00:00:00Z", "2026-12-03T00:00:00Z");
        try {
            EventCatalog.syncStories(List.of(story));
            assertTrue(EventCatalog.EVENTS.size() == fixedCount + 1);
            assertTrue(EventCatalog.EVENTS.get(11).title().equals("Stone Age life"));
            HistoricalEvent shared = EventCatalog.EVENTS.get(fixedCount);
            assertTrue(shared.storyId().equals(-42L));
            assertTrue(TimelineSearch.matches(shared, "shared timeline"));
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
    void standaloneHistoricalImagesAreAssignedToTheirEvents() {
        Map<String, String> expectedImages = Map.of(
                "Early Mesopotamian writing", "early-mesopotamian-writing.jpg",
                "Laws of Hammurabi", "laws-of-hammurabi.jpg",
                "European movable-type printing", "european-movable-type-printing.jpg",
                "Human Genome Project completed", "human-genome-project-completed.jpg",
                "Ghana gains independence", "guana-gains-independence.jpg");

        for (Map.Entry<String, String> entry : expectedImages.entrySet()) {
            HistoricalEvent event = EventCatalog.EVENTS.stream()
                    .filter(candidate -> candidate.title().equals(entry.getKey()))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Missing timeline event " + entry.getKey()));
            assertTrue(event.illustrationSheet().equals(entry.getValue()),
                    "Wrong scene image assigned to " + entry.getKey());
        }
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
