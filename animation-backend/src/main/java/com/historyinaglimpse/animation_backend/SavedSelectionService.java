package com.historyinaglimpse.animation_backend;

import com.historyinaglimpse.animation_backend.auth.AuthService;
import com.historyinaglimpse.animation_backend.auth.Role;
import com.historyinaglimpse.animation_backend.auth.UserAccount.UserProfile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Map;

@Service
public class SavedSelectionService {
    private static final ParameterizedTypeReference<List<SavedSelection>> SELECTIONS =
            new ParameterizedTypeReference<>() { };
    private final RestClient client;
    private final AuthService auth;
    private final HistoricalRecordCatalog catalog;

    public SavedSelectionService(@Value("${supabase.url}") String url,
                                 @Value("${supabase.secret-key}") String key,
                                 AuthService auth,
                                 HistoricalRecordCatalog catalog) {
        if (key.isBlank()) {
            throw new IllegalStateException(
                    "SUPABASE_SECRET_KEY is missing. Add it to the AnimationBackendApplication run configuration.");
        }
        client = RestClient.builder().baseUrl(url).defaultHeader("apikey", key).build();
        this.auth = auth;
        this.catalog = catalog;
    }

    public List<SavedSelection> list(String authorization) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        try {
            List<SavedSelection> rows = client.get()
                    .uri("/rest/v1/saved_selections?select=record_id,saved_at&username=eq.{username}&order=saved_at.desc",
                            user.username())
                    .retrieve().body(SELECTIONS);
            return rows == null ? List.of() : rows;
        } catch (RestClientResponseException ex) {
            throw supabaseError("load saved selections", ex);
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Cannot reach Supabase. Check the backend internet connection and Supabase project URL.");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not load saved selections. Check the AnimationBackendApplication run console.");
        }
    }

    public SavedSelection save(String authorization, String recordId) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        if (recordId == null || catalog.find(recordId).isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Historical record not found.");
        try {
            List<SavedSelection> rows = client.post()
                    .uri("/rest/v1/saved_selections?on_conflict=username,record_id")
                    .header("Prefer", "resolution=merge-duplicates,return=representation")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("username", user.username(), "record_id", recordId))
                    .retrieve().body(SELECTIONS);
            if (rows == null || rows.isEmpty())
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Supabase accepted the save request but returned no saved row. Check that sql/app_users.sql has been run.");
            return rows.get(0);
        } catch (RestClientResponseException ex) {
            throw supabaseError("save selection", ex);
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Cannot reach Supabase. Check the backend internet connection and Supabase project URL.");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not save the selection. Check the AnimationBackendApplication run console.");
        }
    }

    public void remove(String authorization, String recordId) {
        UserProfile user = auth.requireRole(authorization, Role.USER);
        if (recordId == null || catalog.find(recordId).isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Historical record not found.");
        try {
            List<SavedSelection> rows = client.delete()
                    .uri("/rest/v1/saved_selections?username=eq.{username}&record_id=eq.{recordId}",
                            user.username(), recordId)
                    .header("Prefer", "return=representation")
                    .retrieve().body(SELECTIONS);
            if (rows == null || rows.isEmpty())
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Saved selection not found.");
        } catch (RestClientResponseException ex) {
            throw supabaseError("remove saved selection", ex);
        } catch (ResourceAccessException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Cannot reach Supabase. Check the backend internet connection and Supabase project URL.");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not remove the saved selection. Check the AnimationBackendApplication run console.");
        }
    }

    private static ResponseStatusException supabaseError(String operation, RestClientResponseException ex) {
        int status = ex.getStatusCode().value();
        String body = ex.getResponseBodyAsString();
        String code = responseCode(body);
        String message;

        if (status == 401 || status == 403) {
            message = "Supabase rejected the backend key while trying to " + operation
                    + ". Set SUPABASE_SECRET_KEY to this project's secret key (or legacy service_role key) "
                    + "in the AnimationBackendApplication run configuration.";
        } else if (status == 404 || "PGRST205".equals(code) || "42P01".equals(code)) {
            message = "Supabase could not find the saved_selections table. Run sql/app_users.sql "
                    + "in this project's Supabase SQL Editor, then restart the backend.";
        } else {
            message = "Supabase returned HTTP " + status + " while trying to " + operation
                    + (code == null ? ". Check sql/app_users.sql and the backend key." : " (" + code
                    + "). Check sql/app_users.sql and the backend key.");
        }
        return new ResponseStatusException(HttpStatus.BAD_GATEWAY, message);
    }

    /** Read only the public error code; never return the upstream response body or credentials. */
    private static String responseCode(String body) {
        if (body == null || body.isBlank()) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\\"code\\\"\\s*:\\s*\\\"([A-Za-z0-9_-]{1,30})\\\"")
                .matcher(body);
        return matcher.find() ? matcher.group(1) : null;
    }
}
