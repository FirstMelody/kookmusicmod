package com.melody.kookmusic;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import net.neoforged.fml.config.ModConfig;

@Mod(KookMusicMod.MODID)
public class KookMusicMod {
    public static final String MODID = "kookmusic";
    public static final Logger LOGGER = LogUtils.getLogger();

    public KookMusicMod(IEventBus modEventBus) {
        net.neoforged.fml.ModContainer container = net.neoforged.fml.ModList.get().getModContainerById(MODID).orElseThrow();
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        LOGGER.info("KookMusicMod Initializing...");
    }
}
