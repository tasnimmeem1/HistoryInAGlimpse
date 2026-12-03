package org.example.historyinaglimpse;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class TimelineChartCoverageTest {
    @Test
    void everyCatalogEventHasAVisibleTimelineMarker() throws Exception {
        Set<Integer> represented = new HashSet<>();
        List<double[]> cards = new ArrayList<>();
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
                }
            }
        }

        for (int index = 0; index < EventCatalog.EVENTS.size(); index++)
            assertTrue(represented.contains(index), "Missing timeline marker for " + EventCatalog.EVENTS.get(index).title());
        for (int first = 0; first < cards.size(); first++) {
            for (int second = first + 1; second < cards.size(); second++) {
                double[] a = cards.get(first);
                double[] b = cards.get(second);
                assertTrue(a[0] + 130 <= b[0] || b[0] + 130 <= a[0]
                                || a[1] + 92 <= b[1] || b[1] + 92 <= a[1],
                        "Supplemental timeline cards must not overlap");
            }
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
}
