package com.historyinaglimpse.animation_backend;

import com.historyinaglimpse.animation_backend.auth.AuthService;
import com.historyinaglimpse.animation_backend.auth.Role;
import com.historyinaglimpse.animation_backend.auth.UserAccount.UserProfile;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.Arrays;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class StoryService {
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final List<String> IMAGE_TYPES = List.of("image/png", "image/jpeg", "image/gif");
    private static final RowMapper<Story> STORY_ROW = (result, row) -> {
        double latitude = result.getDouble("latitude");
        Double lat = result.wasNull() ? null : latitude;
        double longitude = result.getDouble("longitude");
        Double lon = result.wasNull() ? null : longitude;
        return new Story(result.getLong("id"), result.getString("author_username"),
                result.getString("author_display_name"), result.getString("title"),
                result.getString("content"), result.getString("tags"),
                result.getString("historical_date"), result.getString("place_name"),
                lat, lon, result.getString("image_content_type") != null,
                "PERSONAL",
                result.getString("created_at"), result.getString("updated_at"));
    };
    private static final Pattern YEAR = Pattern.compile("(?<!\\d)(-?\\d{1,3}(?:,\\d{3})+|-?\\d{1,7})(?!\\d)");

    public record StoryImage(String contentType, byte[] data) { }

    private final JdbcTemplate database;
    private final AuthService auth;
    private final GlobalStoryStore globalStories;

    public StoryService(JdbcTemplate database, AuthService auth, GlobalStoryStore globalStories) {
        this.database = database;
        this.auth = auth;
        this.globalStories = globalStories;
    }

    public List<Story> list(String authorization) {
        List<Story> all = new ArrayList<>(globalStories.list());
        auth.currentUser(authorization).ifPresent(user -> all.addAll(database.query(
                "SELECT * FROM shared_stories WHERE author_username = ? ORDER BY created_at DESC, id DESC",
                STORY_ROW, user.username())));
        all.sort(Comparator.comparing(Story::createdAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return List.copyOf(all);
    }

    public Story create(String authorization, StoryController.StoryRequest request) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        validate(request);
        if ("GLOBAL".equalsIgnoreCase(request.scope()))
            return globalStories.create(user.username(), displayName(user), request, timelineYear(request.historicalDate()));
        if (request.scope() != null && !"PERSONAL".equalsIgnoreCase(request.scope()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a global or personal story.");
        String now = OffsetDateTime.now().toString();
        KeyHolder key = new GeneratedKeyHolder();
        database.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO shared_stories "
                            + "(author_username, author_display_name, title, content, tags, historical_date, "
                            + "place_name, latitude, longitude, created_at, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, user.username());
            statement.setString(2, displayName(user));
            statement.setString(3, request.title().strip());
            statement.setString(4, request.content().strip());
            statement.setString(5, cleanTags(request.tags()));
            statement.setString(6, clean(request.historicalDate()));
            statement.setString(7, clean(request.placeName()));
            if (request.latitude() == null) statement.setNull(8, java.sql.Types.DOUBLE);
            else statement.setDouble(8, request.latitude());
            if (request.longitude() == null) statement.setNull(9, java.sql.Types.DOUBLE);
            else statement.setDouble(9, request.longitude());
            statement.setString(10, now);
            statement.setString(11, now);
            return statement;
        }, key);
        Number id = key.getKey();
        if (id == null) throw new IllegalStateException("The story was inserted but its id was not returned.");
        return find(id.longValue());
    }

    public Story update(String authorization, long id, StoryController.StoryRequest request) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        validate(request);
        Story personal = database.query(
                        "SELECT * FROM shared_stories WHERE id = ? AND author_username = ?",
                        STORY_ROW, id, user.username()).stream().findFirst().orElse(null);
        if (personal != null) {
            if ("GLOBAL".equalsIgnoreCase(request.scope()))
                return moveToGlobal(id, user, request);
            if (request.scope() != null && !"PERSONAL".equalsIgnoreCase(request.scope()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a global or personal story.");
            return updatePersonal(id, user, request);
        }

        Story global = globalStories.find(id)
                .filter(story -> story.authorUsername().equals(user.username()))
                .orElseThrow(StoryService::notFound);
        if ("PERSONAL".equalsIgnoreCase(request.scope()))
            return moveToPersonal(id, user, request);
        if (request.scope() != null && !"GLOBAL".equalsIgnoreCase(request.scope()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a global or personal story.");
        Story updated = globalStories.update(id, user.username(), displayName(user), request,
                timelineYear(request.historicalDate()));
        return withImage(updated);
    }

    private Story updatePersonal(long id, UserProfile user, StoryController.StoryRequest request) {
        int changed = database.update(
                "UPDATE shared_stories SET author_display_name = ?, title = ?, content = ?, tags = ?, "
                        + "historical_date = ?, place_name = ?, latitude = ?, longitude = ?, updated_at = ? "
                        + "WHERE id = ? AND author_username = ?",
                displayName(user), request.title().strip(), request.content().strip(),
                cleanTags(request.tags()), clean(request.historicalDate()), clean(request.placeName()),
                request.latitude(), request.longitude(), OffsetDateTime.now().toString(), id, user.username());
        if (changed == 0) throw notFound();
        return find(id);
    }

    private Story moveToPersonal(long id, UserProfile user, StoryController.StoryRequest request) {
        Story current = globalStories.find(id)
                .filter(story -> story.authorUsername().equals(user.username()))
                .orElseThrow(StoryService::notFound);
        StoryImage image = optionalImage("SELECT content_type, image_data FROM story_images WHERE story_id = ?", id);
        Story moved = createPersonal(user, request, image, current.createdAt());
        try {
            globalStories.delete(id, user.username());
            return moved;
        } catch (RuntimeException ex) {
            database.update("DELETE FROM shared_stories WHERE id = ? AND author_username = ?",
                    moved.id(), user.username());
            throw ex;
        }
    }

    private Story moveToGlobal(long id, UserProfile user, StoryController.StoryRequest request) {
        Story current = database.query("SELECT * FROM shared_stories WHERE id = ? AND author_username = ?",
                        STORY_ROW, id, user.username()).stream().findFirst().orElseThrow(StoryService::notFound);
        StoryImage image = optionalImage(
                "SELECT image_content_type AS content_type, image_data FROM shared_stories "
                        + "WHERE id = ? AND author_username = ? AND image_data IS NOT NULL",
                id, user.username());
        Story moved = globalStories.create(user.username(), displayName(user), request,
                timelineYear(request.historicalDate()), current.createdAt());
        try {
            if (image != null) {
                database.update("MERGE INTO story_images (story_id, content_type, image_data) "
                                + "KEY(story_id) VALUES (?, ?, ?)",
                        moved.id(), image.contentType(), image.data());
                globalStories.markImage(moved.id(), user.username(), true);
                moved = globalStories.find(moved.id()).orElseThrow(StoryService::notFound);
            }
            int deleted = database.update(
                    "DELETE FROM shared_stories WHERE id = ? AND author_username = ?", id, user.username());
            if (deleted == 0) throw notFound();
            return moved;
        } catch (RuntimeException ex) {
            database.update("DELETE FROM story_images WHERE story_id = ?", moved.id());
            globalStories.delete(moved.id(), user.username());
            throw ex;
        }
    }

    private Story createPersonal(UserProfile user, StoryController.StoryRequest request,
                                 StoryImage image, String createdAt) {
        String now = OffsetDateTime.now().toString();
        KeyHolder key = new GeneratedKeyHolder();
        database.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO shared_stories "
                            + "(author_username, author_display_name, title, content, tags, historical_date, "
                            + "place_name, latitude, longitude, image_content_type, image_data, created_at, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, user.username());
            statement.setString(2, displayName(user));
            statement.setString(3, request.title().strip());
            statement.setString(4, request.content().strip());
            statement.setString(5, cleanTags(request.tags()));
            statement.setString(6, clean(request.historicalDate()));
            statement.setString(7, clean(request.placeName()));
            if (request.latitude() == null) statement.setNull(8, java.sql.Types.DOUBLE);
            else statement.setDouble(8, request.latitude());
            if (request.longitude() == null) statement.setNull(9, java.sql.Types.DOUBLE);
            else statement.setDouble(9, request.longitude());
            if (image == null) {
                statement.setNull(10, java.sql.Types.VARCHAR);
                statement.setNull(11, java.sql.Types.BLOB);
            } else {
                statement.setString(10, image.contentType());
                statement.setBytes(11, image.data());
            }
            statement.setString(12, createdAt == null ? now : createdAt);
            statement.setString(13, now);
            return statement;
        }, key);
        Number generatedId = key.getKey();
        if (generatedId == null) throw new IllegalStateException("The saved story was not assigned an id.");
        return find(generatedId.longValue());
    }

    private StoryImage optionalImage(String query, Object... args) {
        try {
            return database.queryForObject(query,
                    (result, row) -> new StoryImage(result.getString("content_type"),
                            result.getBytes("image_data")), args);
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }

    public void delete(String authorization, long id) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        if (id < 0) {
            globalStories.delete(id, user.username());
            database.update("DELETE FROM story_images WHERE story_id = ?", id);
            return;
        }
        int changed = database.update("DELETE FROM shared_stories WHERE id = ? AND author_username = ?",
                id, user.username());
        if (changed == 0) throw notFound();
    }

    public Story uploadImage(String authorization, long id, String contentType, byte[] data) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        validateImage(contentType, data);
        if (id < 0) {
            Story story = globalStories.find(id).orElseThrow(StoryService::notFound);
            if (!story.authorUsername().equals(user.username())) throw notFound();
            database.update("MERGE INTO story_images (story_id, content_type, image_data) KEY(story_id) VALUES (?, ?, ?)",
                    id, contentType.toLowerCase(Locale.ROOT), data);
            globalStories.markImage(id, user.username(), true);
            return globalStories.find(id).orElseThrow(StoryService::notFound);
        }
        int changed = database.update(
                "UPDATE shared_stories SET image_content_type = ?, image_data = ?, updated_at = ? "
                        + "WHERE id = ? AND author_username = ?",
                contentType.toLowerCase(java.util.Locale.ROOT), data,
                OffsetDateTime.now().toString(), id, user.username());
        if (changed == 0) throw notFound();
        return find(id);
    }

    public StoryImage image(String authorization, long id) {
        if (id < 0) {
            if (globalStories.find(id).isEmpty()) throw notFound();
            try {
                return database.queryForObject(
                        "SELECT content_type, image_data FROM story_images WHERE story_id = ?",
                        (result, row) -> new StoryImage(result.getString("content_type"),
                                result.getBytes("image_data")), id);
            } catch (EmptyResultDataAccessException ex) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This story has no image.");
            }
        }
        UserProfile user = auth.requireRole(authorization, Role.USER);
        try {
            return database.queryForObject(
                    "SELECT image_content_type, image_data FROM shared_stories "
                            + "WHERE id = ? AND author_username = ? AND image_data IS NOT NULL",
                    (result, row) -> new StoryImage(result.getString("image_content_type"),
                            result.getBytes("image_data")), id, user.username());
        } catch (EmptyResultDataAccessException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "This story has no image.");
        }
    }

    public void removeImage(String authorization, long id) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        if (id < 0) {
            Story story = globalStories.find(id).orElseThrow(StoryService::notFound);
            if (!story.authorUsername().equals(user.username())) throw notFound();
            int removed = database.update("DELETE FROM story_images WHERE story_id = ?", id);
            if (removed == 0) throw notFound();
            globalStories.markImage(id, user.username(), false);
            return;
        }
        int changed = database.update(
                "UPDATE shared_stories SET image_content_type = NULL, image_data = NULL, updated_at = ? "
                        + "WHERE id = ? AND author_username = ? AND image_data IS NOT NULL",
                OffsetDateTime.now().toString(), id, user.username());
        if (changed == 0) throw notFound();
    }

    private Story find(long id) {
        return database.query("SELECT * FROM shared_stories WHERE id = ?", STORY_ROW, id).stream()
                .findFirst().orElseThrow(() -> new IllegalStateException("The saved story could not be reloaded."));
    }

    private Story withImage(Story story) {
        Integer count = database.queryForObject("SELECT COUNT(*) FROM story_images WHERE story_id = ?",
                Integer.class, story.id());
        if (count == null || count == 0 || story.hasImage()) return story;
        return new Story(story.id(), story.authorUsername(), story.authorDisplayName(), story.title(),
                story.content(), story.tags(), story.historicalDate(), story.placeName(),
                story.latitude(), story.longitude(), true, story.scope(), story.createdAt(), story.updatedAt());
    }

    static int timelineYear(String historicalDate) {
        Matcher matcher = YEAR.matcher(historicalDate);
        if (!matcher.find())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Enter a historical date containing a year, such as 1200 BCE or 1776 CE.");
        long year;
        try {
            year = Long.parseLong(matcher.group(1).replace(",", ""));
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the year from the historical date.");
        }
        String date = historicalDate.toUpperCase(Locale.ROOT);
        if (date.contains("CENTURY")) {
            year = (year - 1) * 100 + 50;
        }
        if (date.contains("BCE") || date.contains("BC")) year = -Math.abs(year);
        else if (matcher.group().startsWith("-")) year = -Math.abs(year);
        if (year == 0 || year < Integer.MIN_VALUE || year > Integer.MAX_VALUE)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The historical year is outside the timeline range.");
        return (int) year;
    }

    private static void validate(StoryController.StoryRequest request) {
        if (request == null || request.title() == null || request.title().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a story title.");
        if (request.title().strip().length() > 120)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Titles are at most 120 characters.");
        if (request.content() == null || request.content().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the story.");
        if (request.content().strip().length() > 10000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Stories are at most 10,000 characters.");
        if (request.tags() != null && request.tags().strip().length() > 200)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tags are at most 200 characters.");
        if (request.historicalDate() == null || request.historicalDate().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the historical date or time.");
        if (request.historicalDate().strip().length() > 100)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Historical dates are at most 100 characters.");
        timelineYear(request.historicalDate());
        if (request.placeName() != null && request.placeName().strip().length() > 120)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Place names are at most 120 characters.");
        boolean hasLatitude = request.latitude() != null;
        boolean hasLongitude = request.longitude() != null;
        if (hasLatitude != hasLongitude)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter both map coordinates.");
        if (hasLatitude && (request.latitude() < -90 || request.latitude() > 90
                || request.longitude() < -180 || request.longitude() > 180))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates are outside the map range.");
        if (hasLatitude && (request.placeName() == null || request.placeName().isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name the place for this map pin.");
    }

    private static String displayName(UserProfile user) {
        return user.displayName() == null || user.displayName().isBlank()
                ? user.username() : user.displayName();
    }

    private static String cleanTags(String tags) {
        return tags == null ? "" : tags.strip();
    }

    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    private static void validateImage(String contentType, byte[] data) {
        if (contentType == null || !IMAGE_TYPES.contains(contentType.toLowerCase(java.util.Locale.ROOT)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a PNG, JPEG, or GIF image.");
        if (data == null || data.length == 0)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an image to upload.");
        if (data.length > MAX_IMAGE_BYTES)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Images must be 5 MB or smaller.");
        boolean valid = switch (contentType.toLowerCase(java.util.Locale.ROOT)) {
            case "image/png" -> data.length >= 8 && Arrays.equals(
                    Arrays.copyOf(data, 8), new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
            case "image/jpeg" -> data.length >= 3 && (data[0] & 0xff) == 0xff
                    && (data[1] & 0xff) == 0xd8 && (data[2] & 0xff) == 0xff;
            case "image/gif" -> data.length >= 6 && (new String(data, 0, 6, java.nio.charset.StandardCharsets.US_ASCII)
                    .equals("GIF87a") || new String(data, 0, 6,
                    java.nio.charset.StandardCharsets.US_ASCII).equals("GIF89a"));
            default -> false;
        };
        if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid image.");
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Story not found, or it belongs to another user.");
    }
}
