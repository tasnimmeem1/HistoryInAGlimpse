package com.historyinaglimpse.animation_backend;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** Global community records persisted as the user-story rows of expanded-events.tsv. */
@Component
public final class GlobalStoryStore {
    private static final String MARKER = "USER_STORY";
    private static final int STORY_ID = 9;
    private static final int AUTHOR = 10;
    private static final int DISPLAY_NAME = 11;
    private static final int TAGS = 12;
    private static final int PLACE = 13;
    private static final int LATITUDE = 14;
    private static final int LONGITUDE = 15;
    private static final int CREATED_AT = 16;
    private static final int UPDATED_AT = 17;
    private static final int HAS_IMAGE = 18;

    private final Path file;
    private final AtomicLong ids = new AtomicLong(System.currentTimeMillis() * 1000L);

    @Autowired
    public GlobalStoryStore(@Value("${history.global-events-file:}") String configuredPath) {
        this.file = locateFile(configuredPath);
    }

    GlobalStoryStore(Path file) {
        this.file = file.toAbsolutePath().normalize();
    }

    public synchronized List<Story> list() {
        return readLines().stream().filter(GlobalStoryStore::isStory)
                .map(GlobalStoryStore::toStory).toList();
    }

    public synchronized Optional<Story> find(long id) {
        return list().stream().filter(story -> story.id() == id).findFirst();
    }

    public synchronized Story create(String author, String displayName,
                                     StoryController.StoryRequest request, int year) {
        return create(author, displayName, request, year, null);
    }

    public synchronized Story create(String author, String displayName,
                                     StoryController.StoryRequest request, int year, String createdAt) {
        long id = -ids.incrementAndGet();
        String timestamp = OffsetDateTime.now().toString();
        Story story = new Story(id, author, displayName, request.title().strip(),
                request.content().strip(), clean(request.tags()), clean(request.historicalDate()),
                clean(request.placeName()), request.latitude(), request.longitude(), false,
                "GLOBAL", createdAt == null ? timestamp : createdAt, timestamp);
        List<String> lines = readLines();
        lines.add(toLine(story, year));
        writeLines(lines);
        return story;
    }

    public synchronized Story update(long id, String author, String displayName,
                                     StoryController.StoryRequest request, int year) {
        List<String> lines = readLines();
        boolean found = false;
        Story changed = null;
        String timestamp = OffsetDateTime.now().toString();
        for (int i = 0; i < lines.size(); i++) {
            String[] fields = fields(lines.get(i));
            if (!isStory(fields) || parseId(fields) != id) continue;
            Story current = toStory(fields);
            requireAuthor(current, author);
            changed = new Story(id, author, displayName, request.title().strip(),
                    request.content().strip(), clean(request.tags()), clean(request.historicalDate()),
                    clean(request.placeName()), request.latitude(), request.longitude(),
                    current.hasImage(), "GLOBAL", current.createdAt(), timestamp);
            lines.set(i, toLine(changed, year));
            found = true;
            break;
        }
        if (!found) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Story not found, or it belongs to another user.");
        writeLines(lines);
        return changed;
    }

    public synchronized void delete(long id, String author) {
        List<String> lines = readLines();
        boolean removed = false;
        for (int i = 0; i < lines.size(); i++) {
            String[] fields = fields(lines.get(i));
            if (!isStory(fields) || parseId(fields) != id) continue;
            requireAuthor(toStory(fields), author);
            lines.remove(i);
            removed = true;
            break;
        }
        if (!removed) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Story not found, or it belongs to another user.");
        writeLines(lines);
    }

    public synchronized void markImage(long id, String author, boolean hasImage) {
        List<String> lines = readLines();
        boolean found = false;
        for (int i = 0; i < lines.size(); i++) {
            String[] fields = fields(lines.get(i));
            if (!isStory(fields) || parseId(fields) != id) continue;
            Story current = toStory(fields);
            requireAuthor(current, author);
            if (fields.length <= HAS_IMAGE) fields = java.util.Arrays.copyOf(fields, HAS_IMAGE + 1);
            fields[HAS_IMAGE] = Boolean.toString(hasImage);
            fields[UPDATED_AT] = OffsetDateTime.now().toString();
            lines.set(i, String.join("\t", fields));
            found = true;
            break;
        }
        if (!found) throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Story not found, or it belongs to another user.");
        writeLines(lines);
    }

    private List<String> readLines() {
        try {
            return new ArrayList<>(Files.readAllLines(file, StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new IllegalStateException("Could not read the global timeline file " + file, ex);
        }
    }

    private void writeLines(List<String> lines) {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.write(temporary, lines, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Could not update the global timeline file " + file, ex);
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException ex) {
                throw new IllegalStateException("Could not clean up the global timeline file temporary file.", ex);
            }
        }
    }

    private static Path locateFile(String configuredPath) {
        if (configuredPath != null && !configuredPath.isBlank()) {
            Path configured = Path.of(configuredPath).toAbsolutePath().normalize();
            if (!Files.isRegularFile(configured))
                throw new IllegalStateException("Global timeline file does not exist: " + configured);
            return configured;
        }
        for (Path candidate : List.of(
                Path.of("src\\main\\resources\\expanded-events.tsv"),
                Path.of("..\\src\\main\\resources\\expanded-events.tsv"))) {
            Path absolute = candidate.toAbsolutePath().normalize();
            if (Files.isRegularFile(absolute)) return absolute;
        }
        throw new IllegalStateException("Cannot find src/main/resources/expanded-events.tsv. "
                + "Set history.global-events-file to its writable path.");
    }

    private static String toLine(Story story, int year) {
        return String.join("\t",
                cell(story.title()), Integer.toString(year), "0", cell(story.historicalDate()),
                cell(story.content()), "", "", "-1", MARKER, Long.toString(story.id()),
                cell(story.authorUsername()), cell(story.authorDisplayName()), cell(story.tags()),
                cell(story.placeName()), story.latitude() == null ? "" : story.latitude().toString(),
                story.longitude() == null ? "" : story.longitude().toString(),
                cell(story.createdAt()), cell(story.updatedAt()), Boolean.toString(story.hasImage()));
    }

    private static Story toStory(String line) {
        return toStory(fields(line));
    }

    private static Story toStory(String[] fields) {
        long id = parseId(fields);
        Double latitude = number(fields[LATITUDE]);
        Double longitude = number(fields[LONGITUDE]);
        return new Story(id, decodeCell(fields[AUTHOR]), decodeCell(fields[DISPLAY_NAME]),
                decodeCell(fields[0]), decodeCell(fields[4]), decodeCell(fields[TAGS]),
                decodeCell(fields[3]), decodeCell(fields[PLACE]), latitude, longitude,
                fields.length > HAS_IMAGE && Boolean.parseBoolean(fields[HAS_IMAGE]),
                "GLOBAL", decodeCell(fields[CREATED_AT]), decodeCell(fields[UPDATED_AT]));
    }

    private static boolean isStory(String line) {
        return isStory(fields(line));
    }

    private static boolean isStory(String[] fields) {
        return fields.length > UPDATED_AT && MARKER.equals(fields[8]);
    }

    private static String[] fields(String line) {
        return line.split("\t", -1);
    }

    private static long parseId(String[] fields) {
        return Long.parseLong(fields[STORY_ID]);
    }

    private static Double number(String value) {
        return value.isBlank() ? null : Double.valueOf(value);
    }

    private static void requireAuthor(Story story, String author) {
        if (!story.authorUsername().equals(author))
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND,
                    "Story not found, or it belongs to another user.");
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    private static String cell(String value) {
        return clean(value).replace("\\", "\\\\").replace("\t", "\\t")
                .replace("\r", "\\r").replace("\n", "\\n");
    }

    static String decodeCell(String value) {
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
}
