package org.example.historyinaglimpse;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class TimelineChartCoverageTest {
    @Test
    void everyCatalogEventHasAVisibleTimelineMarker() throws Exception {
        Set<Integer> represented = new HashSet<>();
        List<double[]> cards = new ArrayList<>();
        List<double[]> hotspots = new ArrayList<>();
        try (var source = getClass().getResourceAsStream("/chart-layout.tsv")) {
            assertTrue(source != null, "Chart layout resource must exist");
            try (var reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\t", -1);
                    if (fields.length > 1 && (fields[0].equals("HOTSPOT") || fields[0].equals("EVENT_CARD")))
                        represented.add(Integer.parseInt(fields[1]));
                    if (fields.length == 4 && fields[0].equals("EVENT_CARD"))
                        cards.add(new double[]{Double.parseDouble(fields[2]), Double.parseDouble(fields[3])});
                    if (fields.length >= 6 && fields[0].equals("HOTSPOT"))
                        hotspots.add(new double[]{Double.parseDouble(fields[2]), Double.parseDouble(fields[3]),
                                Double.parseDouble(fields[4]), Double.parseDouble(fields[5])});
                }
            }
        }

        for (int index = 0; index < EventCatalog.EVENTS.size(); index++)
            assertTrue(represented.contains(index), "Missing timeline marker for " + EventCatalog.EVENTS.get(index).title());
        for (int first = 0; first < cards.size(); first++) {
            double[] card = cards.get(first);
            assertTrue(card[1] >= 1104, "Supplemental cards must stay below the timeline year ruler");
            for (int second = first + 1; second < cards.size(); second++) {
                double[] a = cards.get(first);
                double[] b = cards.get(second);
                assertTrue(a[0] + 130 <= b[0] || b[0] + 130 <= a[0]
                                || a[1] + 92 <= b[1] || b[1] + 92 <= a[1],
                        "Supplemental timeline cards must not overlap");
            }
            for (double[] hotspot : hotspots)
                assertTrue(card[0] + 130 <= hotspot[0] || hotspot[0] + hotspot[2] <= card[0]
                                || card[1] + 92 <= hotspot[1] || hotspot[1] + hotspot[3] <= card[1],
                        "Supplemental timeline cards must not cover an existing event");
        }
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
