package com.melody.kookmusic;

import com.melody.kookmusic.api.BotApiClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import net.minecraft.network.protocol.game.ClientboundTabListPacket;

@EventBusSubscriber(modid = KookMusicMod.MODID)
public class MusicTicker {
    private static final Logger LOGGER = KookMusicMod.LOGGER;

    private static long lastPollTimeMs = 0;
    private static final long POLL_INTERVAL_MS = 1000;
    private static boolean isPolling = false;

    // Cache to calculate precise lyric timings
    private static BotApiClient.QueueItem currentSong = null;
    private static long songLocalStartTimeMs = 0;
    private static long songStartBackendElapsedMs = 0;
    private static int currentSongOffsetMs = 0;
    
    // Per-player toggle
    private static final java.util.Set<java.util.UUID> disabledPlayers = new java.util.HashSet<>();

    public static void setGlobalLyricOffset(int offsetMs) {
        currentSongOffsetMs = offsetMs;
    }

    public static void setPlayerLyricEnabled(java.util.UUID playerId, boolean enabled) {
        if (enabled) {
            disabledPlayers.remove(playerId);
        } else {
            disabledPlayers.add(playerId);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = System.currentTimeMillis();

        if (now - lastPollTimeMs >= POLL_INTERVAL_MS && !isPolling) {
            isPolling = true;
            lastPollTimeMs = now;

            BotApiClient.queue().whenComplete((res, err) -> {
                isPolling = false;
                if (err == null && res != null && res.ok) {
                    server.execute(() -> handleQueueResponse(server, res, System.currentTimeMillis()));
                }
            });
        }

        // Tick lyrics if a song is playing and has lyrics
        if (currentSong != null && currentSong.lyrics != null && !currentSong.lyrics.isEmpty()) {
            
            // By default, a positive offset means lyrics appear later.
            // If offset is +1500, we want to look at the lyric that occurred 1500ms *ago*.
            long configDefaultOffset = com.melody.kookmusic.Config.LYRIC_OFFSET.get();
            // User can override current offset, otherwise fallback to config default
            long activeOffset = currentSongOffsetMs != 0 ? currentSongOffsetMs : configDefaultOffset;
            
            // Elapsed = initial bot progressed time AT anchor point + time passed since anchor point - adjustment
            long currentElapsedMs = songStartBackendElapsedMs + (now - songLocalStartTimeMs) - activeOffset;
            
            // Find the active lyric line
            BotApiClient.LyricLine activeLine = null;
            for (int i = 0; i < currentSong.lyrics.size(); i++) {
                BotApiClient.LyricLine line = currentSong.lyrics.get(i);
                if (currentElapsedMs >= line.time) {
                    activeLine = line; // this line is active, but keep searching in case a later line is also active
                } else {
                    break; // since lyrics are sorted by time, future lines won't be active yet
                }
            }

            if (activeLine != null) {
                // Formatting for the action bar
                String displayText = activeLine.text;
                if (activeLine.translated != null && !activeLine.translated.isEmpty()) {
                    displayText += " | " + activeLine.translated; // ActionBar doesn't support \n
                }
                
                Component lyricComp = Component.literal(displayText).withStyle(ChatFormatting.AQUA);
                
                // Send action bar (displayClientMessage with actionBar = true)
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (!disabledPlayers.contains(player.getUUID())) {
                        player.displayClientMessage(lyricComp, true);
                    }
                }
            }
        }
    }

    private static void handleQueueResponse(MinecraftServer server, BotApiClient.QueueResponse res, long fetchTime) {
        BotApiClient.QueueItem newSong = res.current;

        // Detect song change
        boolean songChanged = false;
        if (currentSong == null && newSong != null) {
            songChanged = true;
        } else if (currentSong != null && newSong != null) {
            // Compare title because sometimes song_id might not exist for url sources
            if (!currentSong.title.equals(newSong.title) || 
               // Or if it's the same song but elapsed time jumped backwards by a lot (e.g. looped/restarted)
               (newSong.elapsed_ms < currentSong.elapsed_ms - 5000)) {
                songChanged = true;
            }
        } else if (currentSong != null && newSong == null) {
            // Song stopped
            currentSong = null;
        }

        if (songChanged && newSong != null) {
            // Broadcast new song starting
            Component msg = Component.literal("▶ 正在播放: " + newSong.title + " - " + newSong.artist)
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            server.getPlayerList().broadcastSystemMessage(msg, false);
            
            // Only anchor the local timer when the song actually changes.
            songLocalStartTimeMs = fetchTime;
            songStartBackendElapsedMs = newSong.elapsed_ms;
            currentSongOffsetMs = 0; // Reset offset on new song
        } else if (currentSong != null && newSong != null) {
            // Check if user manually dragged the progress bar backward or forward
            // by a huge margin (> 10 seconds), if the bot supports seeking.
            // If so, we reset our anchor to the newly dragged elapsed time.
            long estimatedElapsedMs = songStartBackendElapsedMs + (fetchTime - songLocalStartTimeMs);
            if (Math.abs(estimatedElapsedMs - newSong.elapsed_ms) > 10000) {
                // Large jump detected (e.g. paused for a long time, or scrubbed timeline)
                songLocalStartTimeMs = fetchTime;
                songStartBackendElapsedMs = newSong.elapsed_ms;
            }
            // Otherwise, we completely ignore Small drifts and rely pure on System.currentTimeMillis()
        }

        // --- Update Tab List Header & Footer
        Component header = Component.empty();
        Component footer = Component.empty();

        if (newSong != null) {
            header = Component.literal("\n▶ 正在播放: " + newSong.title + " - " + newSong.artist + "\n")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);

            if (res.queue != null && res.queue.size() > 0) {
                StringBuilder footerBuilder = new StringBuilder();
                footerBuilder.append("\n§7接下来的歌曲:§r\n");
                for (int i = 0; i < Math.min(5, res.queue.size()); i++) {
                    BotApiClient.QueueItem item = res.queue.get(i);
                    footerBuilder.append("§e").append(i + 1).append(".§r ").append(item.title).append(" - ").append(item.artist);
                    if (i < Math.min(5, res.queue.size()) - 1) {
                        footerBuilder.append("\n");
                    }
                }
                if (res.queue.size() > 5) {
                    footerBuilder.append("\n§8... (还有 ").append(res.queue.size() - 5).append(" 首歌曲)§r");
                }
                footerBuilder.append("\n");
                footer = Component.literal(footerBuilder.toString());
            } else {
                footer = Component.literal("\n§7(无后续待播歌曲)§r\n");
            }
        }
        
        ClientboundTabListPacket tabPacket = new ClientboundTabListPacket(header, footer);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.connection.send(tabPacket);
        }

        currentSong = newSong;
    }
}
