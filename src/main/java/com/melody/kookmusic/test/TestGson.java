package com.melody.kookmusic.test;

import com.google.gson.Gson;
import java.util.List;

public class TestGson {
    public static class QueueResponse {
        public boolean ok;
        public QueueItem current;
    }

    public static class QueueItem {
        public String title;
        public long duration_ms;
        public long elapsed_ms;
        public List<LyricLine> lyrics;
    }

    public static class LyricLine {
        public long time;
        public String text;
        public String translated;
    }

    public static void main(String[] args) {
        String json = "{\"ok\":true,\"current\":{\"title\":\"TestSong\",\"duration_ms\":300000,\"elapsed_ms\":150000,\"lyrics\":[{\"time\":0,\"text\":\"Line 1\"},{\"time\":10000,\"text\":\"Line 2\"}]}}";
        Gson gson = new Gson();
        QueueResponse response = gson.fromJson(json, QueueResponse.class);
        
        System.out.println("Parsed OK: " + response.ok + ", Title: " + response.current.title);
        if (response.current.lyrics != null) {
            System.out.println("Lyrics count: " + response.current.lyrics.size());
            for (LyricLine line : response.current.lyrics) {
                System.out.println("Time: " + line.time + " -> " + line.text);
            }
        } else {
            System.out.println("Lyrics array is NULL!");
        }
    }
}
