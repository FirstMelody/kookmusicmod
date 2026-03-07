package com.melody.kookmusic.command;

import com.melody.kookmusic.api.BotApiClient;
import com.melody.kookmusic.KookMusicMod;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.ChatFormatting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = KookMusicMod.MODID)
public class KookCommand {
    private static final Map<UUID, List<BotApiClient.Song>> searchCache = new HashMap<>();

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("kook")
                .then(Commands.literal("next")
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            source.sendSystemMessage(Component.literal("正在切歌...").withStyle(ChatFormatting.YELLOW));
                            String playerName = source.getPlayer() != null ? source.getPlayer().getScoreboardName() : "控制台";
                            net.minecraft.server.MinecraftServer server = source.getServer();
                            
                            BotApiClient.skip().whenComplete((res, err) -> {
                                if (err != null) {
                                    source.sendSystemMessage(Component.literal("切歌失败: " + err.getMessage()).withStyle(ChatFormatting.RED));
                                } else {
                                    Component msg = Component.literal("⏭ " + playerName + " 切歌了!").withStyle(ChatFormatting.GREEN);
                                    if (server != null) {
                                        server.execute(() -> {
                                            server.getPlayerList().broadcastSystemMessage(msg, false);
                                        });
                                    } else {
                                        source.sendSystemMessage(msg);
                                    }
                                }
                            });
                            return 1;
                        })
                )
                .then(Commands.literal("select")
                        .then(Commands.argument("index", IntegerArgumentType.integer(1))
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    int index = IntegerArgumentType.getInteger(context, "index");

                                    if (source.getPlayer() == null) {
                                        source.sendSystemMessage(Component.literal("只能由玩家执行!").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }
                                    
                                    UUID playerId = source.getPlayer().getUUID();
                                    List<BotApiClient.Song> results = searchCache.get(playerId);
                                    
                                    if (results == null || results.isEmpty()) {
                                        source.sendSystemMessage(Component.literal("没有找到你的搜索记录，请先使用 /kook <关键词> 搜索").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }
                                    
                                    if (index > results.size()) {
                                        source.sendSystemMessage(Component.literal("无效的序号！最大为 " + results.size()).withStyle(ChatFormatting.RED));
                                        return 0;
                                    }
                                    
                                    BotApiClient.Song song = results.get(index - 1);
                                    source.sendSystemMessage(Component.literal("正在请求播放: " + song.name).withStyle(ChatFormatting.YELLOW));
                                    
                                    String playerName = source.getPlayer().getScoreboardName();
                                    net.minecraft.server.MinecraftServer server = source.getServer();
                                    
                                    BotApiClient.play(song).whenComplete((res, err) -> {
                                        if (err != null) {
                                            source.sendSystemMessage(Component.literal("播放失败: " + err.getMessage()).withStyle(ChatFormatting.RED));
                                        } else {
                                            Component msg = Component.literal("🎵 " + playerName + " 点播了: " + res.song.name + " - " + res.song.artist).withStyle(ChatFormatting.GREEN);
                                            if (server != null) {
                                                server.execute(() -> {
                                                    server.getPlayerList().broadcastSystemMessage(msg, false);
                                                });
                                            } else {
                                                source.sendSystemMessage(msg);
                                            }
                                        }
                                    });
                                    
                                    return 1;
                                })
                        )
                )
                .then(Commands.literal("queue")
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            source.sendSystemMessage(Component.literal("正在获取队列...").withStyle(ChatFormatting.YELLOW));
                            
                            BotApiClient.queue().whenComplete((res, err) -> {
                                if (err != null) {
                                    source.sendSystemMessage(Component.literal("获取队列失败: " + err.getMessage()).withStyle(ChatFormatting.RED));
                                } else if (res == null) {
                                    source.sendSystemMessage(Component.literal("队列获取为空").withStyle(ChatFormatting.RED));
                                } else {
                                    if (res.current != null) {
                                        long currentMins = (res.current.elapsed_ms / 1000) / 60;
                                        long currentSecs = (res.current.elapsed_ms / 1000) % 60;
                                        long totalMins = (res.current.duration_ms / 1000) / 60;
                                        long totalSecs = (res.current.duration_ms / 1000) % 60;
                                        String timeStr = String.format("%02d:%02d / %02d:%02d", currentMins, currentSecs, totalMins, totalSecs);
                                        source.sendSystemMessage(Component.literal("▶ 正在播放: " + res.current.title + " - " + res.current.artist + " [" + timeStr + "]").withStyle(ChatFormatting.GREEN));
                                    } else {
                                        source.sendSystemMessage(Component.literal("⏹ 当前没有正在播放的歌曲").withStyle(ChatFormatting.GRAY));
                                    }
                                    
                                    if (res.queue != null && res.queue.size() > 0) {
                                        source.sendSystemMessage(Component.literal("🎶 播放队列:").withStyle(ChatFormatting.AQUA));
                                        for (int i = 0; i < Math.min(10, res.queue.size()); i++) {
                                            BotApiClient.QueueItem item = res.queue.get(i);
                                            source.sendSystemMessage(Component.literal((i + 1) + ". " + item.title + " - " + item.artist).withStyle(ChatFormatting.WHITE));
                                        }
                                        if (res.queue.size() > 10) {
                                            source.sendSystemMessage(Component.literal("... (还有 " + (res.queue.size() - 10) + " 首歌曲)").withStyle(ChatFormatting.GRAY));
                                        }
                                    } else {
                                        source.sendSystemMessage(Component.literal("队列中没有后续歌曲").withStyle(ChatFormatting.GRAY));
                                    }
                                }
                            });
                            return 1;
                        })
                )
                .then(Commands.literal("offset")
                        .then(Commands.argument("ms", IntegerArgumentType.integer(-10000, 10000))
                            .executes(context -> {
                                int offset = IntegerArgumentType.getInteger(context, "ms");
                                com.melody.kookmusic.MusicTicker.setGlobalLyricOffset(offset);
                                context.getSource().sendSystemMessage(Component.literal("当前歌曲歌词偏移已设为: " + offset + "ms").withStyle(ChatFormatting.GREEN));
                                return 1;
                            })
                        )
                )
                .then(Commands.literal("lyric")
                        .then(Commands.literal("on")
                            .executes(context -> {
                                if (context.getSource().getPlayer() != null) {
                                    com.melody.kookmusic.MusicTicker.setPlayerLyricEnabled(context.getSource().getPlayer().getUUID(), true);
                                    context.getSource().sendSystemMessage(Component.literal("已开启歌词显示").withStyle(ChatFormatting.GREEN));
                                }
                                return 1;
                            })
                        )
                        .then(Commands.literal("off")
                            .executes(context -> {
                                if (context.getSource().getPlayer() != null) {
                                    com.melody.kookmusic.MusicTicker.setPlayerLyricEnabled(context.getSource().getPlayer().getUUID(), false);
                                    context.getSource().sendSystemMessage(Component.literal("已关闭歌词显示").withStyle(ChatFormatting.GREEN));
                                }
                                return 1;
                            })
                        )
                )
                .then(Commands.literal("qq")
                        .then(Commands.argument("keyword", StringArgumentType.greedyString())
                                .executes(context -> {
                                    CommandSourceStack source = context.getSource();
                                    String keyword = StringArgumentType.getString(context, "keyword");

                                    if (source.getPlayer() == null) {
                                        source.sendSystemMessage(Component.literal("只能由玩家执行!").withStyle(ChatFormatting.RED));
                                        return 0;
                                    }

                                    UUID playerId = source.getPlayer().getUUID();
                                    source.sendSystemMessage(Component.literal("正在 QQ音乐 搜索: " + keyword).withStyle(ChatFormatting.YELLOW));

                                    BotApiClient.searchQQ(keyword).whenComplete((res, err) -> {
                                        if (err != null || res.results == null || res.results.isEmpty()) {
                                            String msg = err != null ? err.getMessage() : "未找到匹配的歌曲";
                                            source.sendSystemMessage(Component.literal("搜索失败或无结果: " + msg).withStyle(ChatFormatting.RED));
                                        } else {
                                            searchCache.put(playerId, res.results);
                                            source.sendSystemMessage(Component.literal("🔍 QQ音乐 搜索结果: " + keyword).withStyle(ChatFormatting.GREEN));
                                            
                                            for (int i = 0; i < Math.min(10, res.results.size()); i++) {
                                                BotApiClient.Song song = res.results.get(i);
                                                int index = i + 1;
                                                
                                                MutableComponent selectBtn = Component.literal("[选择此项]")
                                                        .withStyle(Style.EMPTY
                                                                .withColor(ChatFormatting.GREEN)
                                                                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/kook select " + index))
                                                        );
                                                        
                                                MutableComponent line = Component.literal(index + ". " + song.name + " - " + song.artist + " ")
                                                        .withStyle(ChatFormatting.WHITE)
                                                        .append(selectBtn);
                                                        
                                                source.sendSystemMessage(line);
                                            }
                                        }
                                    });
                                    return 1;
                                })
                        )
                )
                .then(Commands.argument("keyword", StringArgumentType.greedyString())
                        .executes(context -> {
                            CommandSourceStack source = context.getSource();
                            String keyword = StringArgumentType.getString(context, "keyword");

                            if (source.getPlayer() == null) {
                                source.sendSystemMessage(Component.literal("只能由玩家执行!").withStyle(ChatFormatting.RED));
                                return 0;
                            }

                            UUID playerId = source.getPlayer().getUUID();
                            source.sendSystemMessage(Component.literal("正在搜索: " + keyword).withStyle(ChatFormatting.YELLOW));

                            BotApiClient.search(keyword).whenComplete((res, err) -> {
                                if (err != null || res.results == null || res.results.isEmpty()) {
                                    String msg = err != null ? err.getMessage() : "未找到匹配的歌曲";
                                    source.sendSystemMessage(Component.literal("搜索失败或无结果: " + msg).withStyle(ChatFormatting.RED));
                                } else {
                                    searchCache.put(playerId, res.results);
                                    source.sendSystemMessage(Component.literal("🔍 搜索结果: " + keyword).withStyle(ChatFormatting.AQUA));
                                    
                                    for (int i = 0; i < Math.min(10, res.results.size()); i++) {
                                        BotApiClient.Song song = res.results.get(i);
                                        int index = i + 1;
                                        
                                        MutableComponent selectBtn = Component.literal("[选择此项]")
                                                .withStyle(Style.EMPTY
                                                        .withColor(ChatFormatting.GREEN)
                                                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/kook select " + index))
                                                );
                                                
                                        MutableComponent line = Component.literal(index + ". " + song.name + " - " + song.artist + " ")
                                                .withStyle(ChatFormatting.WHITE)
                                                .append(selectBtn);
                                                
                                        source.sendSystemMessage(line);
                                    }
                                }
                            });
                            return 1;
                        })
                )
        );
    }
}
