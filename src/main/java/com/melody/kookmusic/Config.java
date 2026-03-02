package com.melody.kookmusic;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<String> API_BASE_URL;
    public static final ModConfigSpec.ConfigValue<String> API_TOKEN;
    public static final ModConfigSpec.ConfigValue<Integer> LYRIC_OFFSET;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        
        builder.push("general");
        API_BASE_URL = builder
                .comment("The base URL of the KookMusicBot WebUI (without trailing slash). Note: for HTTP Basic Auth, you can put credentials in URL like https://user:pass@example.com")
                .define("apiBaseUrl", "http://localhost:5000");
        API_TOKEN = builder
                .comment("Optional API Token to use. If provided, will be sent as an Authorization header (e.g. Bearer <token>)")
                .define("apiToken", "");

        LYRIC_OFFSET = builder
                .comment("Default time offset (in milliseconds) for lyrics synchronization. Positive means lyrics appear later.")
                .defineInRange("lyricOffsetMs", 1500, -10000, 10000);
        builder.pop();

        SPEC = builder.build();
    }
}
