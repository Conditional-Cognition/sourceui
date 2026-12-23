package com.cogworks.sourceui.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {

    public enum SourceUIMode {
        MINIMAL,
        NORMAL
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<SourceUIMode> MODE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MODE = builder
            .translation("sourceui.config.mode")
            .defineEnum("source_mode", SourceUIMode.MINIMAL);
        SPEC = builder.build();
    }
}