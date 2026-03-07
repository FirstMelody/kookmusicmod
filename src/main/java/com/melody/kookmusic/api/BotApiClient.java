package com.melody.kookmusic.api;

import com.google.gson.Gson;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.Map;
import java.util.List;

import com.melody.kookmusic.Config;

public class BotApiClient {
    private static final HttpClient client = HttpClient.newBuilder()
            .connectTimeout(java.time.Duration.ofSeconds(30))
            .build();
    private static final Gson gson = new Gson();

    private static String getApiBase() {
        return Config.API_BASE_URL.get();
    }

    public static CompletableFuture<SearchResponse> search(String keyword) {
        String json = gson.toJson(Map.of("keyword", keyword));
        return sendRequest(getApiBase() + "/api/search", HttpRequest.BodyPublishers.ofString(json))
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return gson.fromJson(response.body(), SearchResponse.class);
                    }
                    throw new RuntimeException("Search failed (HTTP " + response.statusCode() + "): " + response.body());
                });
    }

    public static CompletableFuture<SearchResponse> searchQQ(String keyword) {
        String json = gson.toJson(Map.of("keyword", keyword));
        return sendRequest(getApiBase() + "/api/qqmusic/search", HttpRequest.BodyPublishers.ofString(json))
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        SearchResponse res = gson.fromJson(response.body(), SearchResponse.class);
                        if (res != null && res.results != null) {
                            for (Song song : res.results) {
                                song.source = "qqmusic";
                            }
                        }
                        return res;
                    }
                    throw new RuntimeException("QQ Music Search failed (HTTP " + response.statusCode() + "): " + response.body());
                });
    }

    public static CompletableFuture<PlayResponse> play(Song song) {
        String json = gson.toJson(Map.of(
            "song_id", song.id,
            "source", song.source != null ? song.source : "netease",
            "mid", song.mid != null ? song.mid : ""
        ));
        return sendRequest(getApiBase() + "/api/minecraft/play", HttpRequest.BodyPublishers.ofString(json))
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return gson.fromJson(response.body(), PlayResponse.class);
                    } else if (response.statusCode() == 400 || response.statusCode() == 500) {
                        ErrorResponse err = gson.fromJson(response.body(), ErrorResponse.class);
                        throw new RuntimeException(err.error != null ? err.error : "Play failed (HTTP " + response.statusCode() + ")");
                    }
                    throw new RuntimeException("Play failed (HTTP " + response.statusCode() + "): " + response.body());
                });
    }

    public static CompletableFuture<SkipResponse> skip() {
        return sendRequest(getApiBase() + "/api/minecraft/skip", HttpRequest.BodyPublishers.noBody())
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return gson.fromJson(response.body(), SkipResponse.class);
                    } else if (response.statusCode() == 400 || response.statusCode() == 500) {
                        ErrorResponse err = gson.fromJson(response.body(), ErrorResponse.class);
                        throw new RuntimeException(err.error != null ? err.error : "Skip failed (HTTP " + response.statusCode() + ")");
                    }
                    throw new RuntimeException("Skip failed (HTTP " + response.statusCode() + "): " + response.body());
                });
    }

    public static CompletableFuture<QueueResponse> queue() {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(getApiBase() + "/api/minecraft/queue"))
                .GET();
                
        // Add HTTP Basic Auth if userInfo is present in the URL
        URI targetUri = URI.create(getApiBase());
        if (targetUri.getUserInfo() != null) {
            String credentials = targetUri.getUserInfo();
            String encoded = java.util.Base64.getEncoder().encodeToString(credentials.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + encoded);
        }
        
        // Optionally append API token from config if added to Config.java
        String token = Config.API_TOKEN.get();
        if (token != null && !token.isEmpty()) {
            builder.header("Authorization", token.startsWith("Basic ") || token.startsWith("Bearer ") ? token : "Bearer " + token);
        }

        return client.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return gson.fromJson(response.body(), QueueResponse.class);
                    } else if (response.statusCode() == 400 || response.statusCode() == 500) {
                        ErrorResponse err = gson.fromJson(response.body(), ErrorResponse.class);
                        throw new RuntimeException(err.error != null ? err.error : "Queue failed (HTTP " + response.statusCode() + ")");
                    }
                    throw new RuntimeException("Queue failed (HTTP " + response.statusCode() + "): " + response.body());
                });
    }

    private static CompletableFuture<HttpResponse<String>> sendRequest(String url, HttpRequest.BodyPublisher bodyPublisher) {
        URI targetUri = URI.create(url);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(targetUri)
                .header("Content-Type", "application/json")
                .POST(bodyPublisher);
        
        // Add HTTP Basic Auth if userInfo is present in the URL
        if (targetUri.getUserInfo() != null) {
            String credentials = targetUri.getUserInfo();
            String encoded = java.util.Base64.getEncoder().encodeToString(credentials.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            builder.header("Authorization", "Basic " + encoded);
        }
        
        // Optionally append API token from config if added to Config.java
        String token = Config.API_TOKEN.get();
        if (token != null && !token.isEmpty()) {
            builder.header("Authorization", token.startsWith("Basic ") || token.startsWith("Bearer ") ? token : "Bearer " + token);
        }

        return client.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    public static class SearchResponse {
        public List<Song> results;
    }

    public static class Song {
        public long id;
        public String mid;
        public String name;
        public String artist;
        public String alias;
        public long duration_ms;
        public String source = "netease";
    }

    public static class PlayResponse {
        public boolean ok;
        public PlaySong song;
    }
    
    public static class PlaySong {
        public String name;
        public String artist;
    }

    public static class SkipResponse {
        public boolean ok;
        public String message;
    }
    
    public static class ErrorResponse {
        public String error;
    }

    public static class QueueResponse {
        public boolean ok;
        public QueueItem current;
        public List<QueueItem> queue;
    }

    public static class QueueItem {
        public String title;
        public String artist;
        public long duration_ms;
        public long elapsed_ms;
        public List<LyricLine> lyrics;
    }

    public static class LyricLine {
        public long time;
        public String text;
        public String translated;
    }
}
