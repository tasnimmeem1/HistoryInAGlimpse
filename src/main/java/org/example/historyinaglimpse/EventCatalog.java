package org.example.historyinaglimpse;
import java.util.ArrayList;
import java.util.List;
final class EventCatalog {
    private static final List<HistoricalEvent> BASE_EVENTS = List.of(
        new HistoricalEvent("Declaration of Independence", 1776, 7, "On July 4, 1776, the Continental Congress adopted the Declaration of Independence. The document explained the colonies' decision to separate from British rule. Adoption on July 4 and the later signing of the engrossed copy were different steps.", "https://www.archives.gov/milestone-documents/declaration-of-independence"),
        new HistoricalEvent("French Revolution begins", 1789, 7, "In 1789, the French Revolution began. Unrest challenged the monarchy and the existing political order. Thomas Jefferson, then in Paris, witnessed the early events. The chart places this turning point beside the other late eighteenth-century Atlantic events.", "https://www.archives.gov/exhibits/eyewitness/assets/html/1.intro.html")
    );
    static final List<HistoricalEvent> EVENTS = new ArrayList<>(loadEvents());

    static synchronized void syncStories(List<Session.Story> stories) {
        EVENTS.removeIf(event -> event.storyId() != null);
        stories.stream().map(EventCatalog::storyEvent).forEach(EVENTS::add);
    }

    private static HistoricalEvent storyEvent(Session.Story story) {
        return new HistoricalEvent(story.title(), yearFromDate(story.historicalDate()), 0,
                story.content(), "", story.historicalDate(), "", -1, story.id(), story.scope(),
                story.authorDisplayName(), story.tags(), story.placeName(), story.latitude(),
                story.longitude(), story.hasImage());
    }

    private static int yearFromDate(String date) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?<!\\d)(-?\\d{1,3}(?:,\\d{3})+|-?\\d{1,7})(?!\\d)")
                .matcher(date == null ? "" : date);
        if (!matcher.find()) return 0;
        int year = Integer.parseInt(matcher.group(1).replace(",", ""));
        String upper = date.toUpperCase(java.util.Locale.ROOT);
        if (upper.contains("CENTURY")) year = (year - 1) * 100 + 50;
        return upper.contains("BCE") || upper.contains("BC") ? -Math.abs(year) : year;
    }

    private static String decodeCell(String value) {
        StringBuilder decoded = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (current == '\\' && i + 1 < value.length()) {
                char escaped = value.charAt(++i);
                decoded.append(switch (escaped) {
                    case 't' -> '\t';
                    case 'r' -> '\r';
                    case 'n' -> '\n';
                    case '\\' -> '\\';
                    default -> '\\' + String.valueOf(escaped);
                });
            } else {
                decoded.append(current);
            }
        }
        return decoded.toString();
    }

    private static List<HistoricalEvent> loadEvents() {
        var events = new java.util.ArrayList<>(BASE_EVENTS);
        try (var input = EventCatalog.class.getResourceAsStream("/additional-events.tsv")) {
            if (input == null) throw new IllegalStateException("Missing civilization entries");
            var reader = new java.io.BufferedReader(new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] f = line.split("\t", -1);
                if (f.length != 7) throw new IllegalStateException("Invalid civilization entry");
                events.add(new HistoricalEvent(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                    f[4], f[5], f[3], "prehistory-vignettes.png", Integer.parseInt(f[6])));
            }
        } catch (java.io.IOException ex) { throw new IllegalStateException("Cannot load civilizations", ex); }
        try (var input = EventCatalog.class.getResourceAsStream("/expanded-events.tsv")) {
            if (input == null) throw new IllegalStateException("Missing expanded history entries");
            var reader = new java.io.BufferedReader(new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] f = line.split("\t", -1);
                if (f.length == 8) {
                    events.add(new HistoricalEvent(f[0], Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                        f[4], f[5], f[3], f[6], Integer.parseInt(f[7])));
                } else if (f.length >= 18 && f[8].equals("USER_STORY")) {
                    // User stories are synchronized from the API and rendered in a separate chart rail.
                } else {
                    throw new IllegalStateException("Invalid history entry");
                }
            }
        } catch (java.io.IOException ex) { throw new IllegalStateException("Cannot load history", ex); }
        return events;
    }
    private EventCatalog() {}
}
