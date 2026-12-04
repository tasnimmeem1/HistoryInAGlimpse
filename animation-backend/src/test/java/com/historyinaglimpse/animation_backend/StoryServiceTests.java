package com.historyinaglimpse.animation_backend;

import com.historyinaglimpse.animation_backend.auth.AuthService;
import com.historyinaglimpse.animation_backend.auth.Role;
import com.historyinaglimpse.animation_backend.auth.UserAccount;
import com.historyinaglimpse.animation_backend.auth.UserStore;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class StoryServiceTests {
    private static final class MemoryUsers implements UserStore {
        private final Map<String, UserAccount> users = new HashMap<>();
        private long nextId = 1;
        public Optional<UserAccount> findByUsername(String username) { return Optional.ofNullable(users.get(username)); }
        public Optional<UserAccount> findByGoogleSub(String sub) { return Optional.empty(); }
        public UserAccount create(String username, String displayName, String hash, String sub, Role role) {
            UserAccount user = new UserAccount(nextId++, username, displayName, hash, sub, role);
            users.put(username, user);
            return user;
        }
        public List<UserAccount> findAll() { return List.copyOf(users.values()); }
        public UserAccount update(String username, Map<String, String> columns) { return users.get(username); }
    }

    private StoryService stories;
    private String ada;
    private String grace;
    private Path globalFile;

    @BeforeEach
    void setUp() {
        JdbcDataSource source = new JdbcDataSource();
        source.setURL("jdbc:h2:mem:stories-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        JdbcTemplate database = new JdbcTemplate(source);
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(source);
        MemoryUsers users = new MemoryUsers();
        AuthService auth = new AuthService(users);
        auth.register("ada", "Ada", "longenough");
        auth.register("grace", "Grace", "longenough");
        ada = "Bearer " + auth.login("ada", "longenough").token();
        grace = "Bearer " + auth.login("grace", "longenough").token();
        try {
            globalFile = Files.createTempFile("expanded-events-", ".tsv");
            Files.writeString(globalFile, "Existing record\t1200\t0\tc. 1200 CE\tDescription\t\t\t0\n");
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
        stories = new StoryService(database, auth, new GlobalStoryStore(globalFile));
    }

    @Test
    void createsListsUpdatesAndDeletesStoriesWithAuthorChecks() {
        StoryController.StoryRequest input = new StoryController.StoryRequest(
                " A story ", " History happened. ", " ancient ",
                "c. 1200 BCE", "Ur", 30.96, 46.10, "PERSONAL");
        Story created = stories.create(ada, input);
        assertEquals("ada", created.authorUsername());
        assertEquals("Ada", created.authorDisplayName());
        assertEquals("A story", created.title());
        assertEquals("History happened.", created.content());
        assertEquals("ancient", created.tags());
        assertEquals("c. 1200 BCE", created.historicalDate());
        assertEquals("Ur", created.placeName());
        assertEquals(30.96, created.latitude());
        assertEquals(created.createdAt(), created.updatedAt());
        assertEquals(List.of(created), stories.list(ada));
        assertTrue(stories.list(grace).isEmpty());

        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        Story withImage = stories.uploadImage(ada, created.id(), "image/png", png);
        assertTrue(withImage.hasImage());
        StoryService.StoryImage downloaded = stories.image(ada, created.id());
        assertEquals("image/png", downloaded.contentType());
        assertArrayEquals(png, downloaded.data());
        assertEquals(HttpStatus.NOT_FOUND, status(() -> stories.image(grace, created.id())));
        assertEquals(HttpStatus.BAD_REQUEST, status(() ->
                stories.uploadImage(ada, created.id(), "image/svg+xml", png)));
        assertEquals(HttpStatus.NOT_FOUND, status(() ->
                stories.uploadImage(grace, created.id(), "image/png", png)));

        Story updated = stories.update(ada, created.id(),
                new StoryController.StoryRequest("Updated", "Changed text", "roman",
                        "1200 BCE", "Ur", 30.96, 46.10, "PERSONAL"));
        assertEquals("Updated", updated.title());
        assertEquals("Ada", updated.authorDisplayName());
        assertEquals(created.createdAt(), updated.createdAt());
        assertNotEquals(created.updatedAt(), updated.updatedAt());
        assertEquals(1, stories.list(ada).size());

        assertEquals(HttpStatus.NOT_FOUND, status(() -> stories.update(grace, created.id(), input)));
        assertEquals(HttpStatus.NOT_FOUND, status(() -> stories.delete(grace, created.id())));
        assertEquals(HttpStatus.UNAUTHORIZED, status(() -> stories.image(null, created.id())));
        stories.delete(ada, created.id());
        assertTrue(stories.list(ada).isEmpty());
    }

    @Test
    void validatesStoryInputAndRequiresLogin() {
        assertEquals(HttpStatus.BAD_REQUEST, status(() -> stories.create(ada,
                new StoryController.StoryRequest("", "content", "", "1 CE", "", null, null, "PERSONAL"))));
        assertEquals(HttpStatus.BAD_REQUEST, status(() -> stories.create(ada,
                new StoryController.StoryRequest("title", "content", "", "1 CE", "", 0.0, null, "PERSONAL"))));
        assertTrue(stories.list(null).isEmpty());
    }

    @Test
    void savesGlobalStoriesIntoExpandedEventsTsvAndKeepsPersonalStoriesPrivate() throws Exception {
        StoryController.StoryRequest global = new StoryController.StoryRequest(
                "Global story", "Timeline contribution\nSecond paragraph\twith tab", "history", "c. 1,200 BCE",
                "", null, null, "GLOBAL");
        Story created = stories.create(ada, global);
        assertTrue(created.id() < 0);
        assertEquals("GLOBAL", created.scope());
        assertEquals("Timeline contribution\nSecond paragraph\twith tab",
                new GlobalStoryStore(globalFile).find(created.id()).orElseThrow().content());
        assertEquals(-1200, StoryService.timelineYear("c. 1,200 BCE"));
        assertTrue(Files.readString(globalFile).contains("Global story\t-1200\t0"));
        assertEquals(1, stories.list(ada).size());
        assertEquals(1, stories.list(grace).size());
        assertEquals(1, stories.list(null).size());
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        stories.uploadImage(ada, created.id(), "image/png", png);
        assertArrayEquals(png, stories.image(null, created.id()).data());

        Story updated = stories.update(ada, created.id(), new StoryController.StoryRequest(
                "Changed global", "Updated contribution", "updated", "1776 CE",
                "", null, null, "GLOBAL"));
        assertEquals("Changed global", updated.title());
        assertEquals(1, stories.list(ada).size());
        stories.delete(ada, updated.id());
        assertTrue(stories.list(ada).isEmpty());
        assertTrue(Files.readString(globalFile).contains("Existing record"));
        assertFalse(Files.readString(globalFile).contains("Changed global"));
    }

    @Test
    void changingVisibilityMovesStoryAndPreservesItsPicture() throws Exception {
        Story personal = stories.create(ada, new StoryController.StoryRequest(
                "Private to global", "Contribution", "tag", "1200 BCE",
                "", null, null, "PERSONAL"));
        byte[] image = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        stories.uploadImage(ada, personal.id(), "image/png", image);

        Story global = stories.update(ada, personal.id(), new StoryController.StoryRequest(
                personal.title(), personal.content(), personal.tags(), personal.historicalDate(),
                personal.placeName(), personal.latitude(), personal.longitude(), "GLOBAL"));
        assertTrue(global.id() < 0);
        assertEquals("GLOBAL", global.scope());
        assertEquals(personal.createdAt(), global.createdAt());
        assertTrue(global.hasImage());
        assertEquals(List.of(global), stories.list(grace));
        assertArrayEquals(image, stories.image(null, global.id()).data());
        assertEquals(HttpStatus.NOT_FOUND, status(() -> stories.image(grace, personal.id())));

        Story privateAgain = stories.update(ada, global.id(), new StoryController.StoryRequest(
                global.title(), global.content(), global.tags(), global.historicalDate(),
                global.placeName(), global.latitude(), global.longitude(), "PERSONAL"));
        assertTrue(privateAgain.id() > 0);
        assertEquals("PERSONAL", privateAgain.scope());
        assertEquals(personal.createdAt(), privateAgain.createdAt());
        assertTrue(privateAgain.hasImage());
        assertTrue(stories.list(grace).isEmpty());
        assertArrayEquals(image, stories.image(ada, privateAgain.id()).data());
        assertTrue(Files.readString(globalFile).contains("Existing record"));
        assertFalse(Files.readString(globalFile).contains("Private to global"));
    }

    @Test
    void changingVisibilityFindsLegacyGlobalStoriesByTheirStoredRecord() throws Exception {
        long legacyId = 987654321L;
        Files.writeString(globalFile, String.join("\t",
                "Legacy global story", "-1200", "0", "1200 BCE", "A legacy contribution",
                "", "", "-1", "USER_STORY", Long.toString(legacyId), "ada", "Ada",
                "legacy", "", "", "", "2025-01-01T00:00:00Z", "2025-01-01T00:00:00Z", "false")
                + System.lineSeparator(), java.nio.file.StandardOpenOption.APPEND);

        Story personal = stories.update(ada, legacyId, new StoryController.StoryRequest(
                "Legacy global story", "A legacy contribution", "legacy", "1200 BCE",
                "", null, null, "PERSONAL"));

        assertTrue(personal.id() > 0);
        assertEquals("PERSONAL", personal.scope());
        assertTrue(Files.readString(globalFile).contains("Existing record"));
        assertFalse(Files.readString(globalFile).contains("Legacy global story"));
        assertTrue(stories.list(grace).isEmpty());
    }

    private static HttpStatus status(Runnable action) {
        return HttpStatus.valueOf(assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }
}
