package com.historyinaglimpse.animation_backend;

import org.springframework.stereotype.Component;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Component
public final class HistoricalRecordCatalog {
    private static final java.util.Set<String> STONE_AGE_RECORDS = java.util.Set.of(
            "Stone Age life", "Stone tools", "Early farming in the Levant");

    private final List<HistoricalRecord> records;
    private final Map<String, HistoricalRecord> byId;

    public HistoricalRecordCatalog() {
        List<HistoricalRecord> loaded = new ArrayList<>();
        readTsv("additional-events.tsv", 7, loaded);
        loaded.removeIf(record -> !STONE_AGE_RECORDS.contains(record.title()));
        loaded.sort(Comparator.comparingInt(HistoricalRecord::year).thenComparing(HistoricalRecord::title));
        Map<String, Integer> collisions = new HashMap<>();
        List<HistoricalRecord> unique = new ArrayList<>();
        for (HistoricalRecord record : loaded) {
            String base = slug(record.title()) + "-" + Math.abs(record.year());
            int collision = collisions.merge(base, 1, Integer::sum);
            String id = collision == 1 ? base : base + "-" + collision;
            unique.add(new HistoricalRecord(id, record.title(), record.year(), record.lane(),
                    record.date(), record.description(), record.source()));
        }
        records = List.copyOf(unique);
        byId = records.stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                HistoricalRecord::id, record -> record));
    }

    public List<HistoricalRecord> all() {
        return records;
    }

    public Optional<HistoricalRecord> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    private static void readTsv(String name, int expectedFields, List<HistoricalRecord> output) {
        try (var stream = HistoricalRecordCatalog.class.getResourceAsStream("/" + name)) {
            if (stream == null) throw new IllegalStateException("Missing historical catalog resource: " + name);
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank()) continue;
                    String[] fields = line.split("\t", -1);
                    if (fields.length > 8 && "USER_STORY".equals(fields[8])) continue;
                    if (fields.length != expectedFields)
                        throw new IllegalStateException("Invalid historical catalog entry in " + name);
                    output.add(new HistoricalRecord("", fields[0], Integer.parseInt(fields[1]),
                            Integer.parseInt(fields[2]), fields[3], fields[4], fields[5]));
                }
            }
        } catch (IOException | NumberFormatException ex) {
            throw new IllegalStateException("Cannot load historical catalog resource: " + name, ex);
        }
    }

    private static String slug(String title) {
        return title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }
}
