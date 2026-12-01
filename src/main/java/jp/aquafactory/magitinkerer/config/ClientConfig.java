package jp.aquafactory.magitinkerer.config;

import jp.aquafactory.magitinkerer.item.wrench.WrenchNetwork;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientConfig {
    public static final ModConfigSpec.IntValue SOLID_RADIUS;
    public static final ModConfigSpec.IntValue MAX_SOLID_LINKS;
    public static final ModConfigSpec.IntValue SEARCH_INTERVAL;
    public static final ModConfigSpec.IntValue MAX_CANDIDATES;
    public static final ModConfigSpec.IntValue LINGER_TICKS;
    public static final ModConfigSpec.DoubleValue DASH_INTERVAL;
    public static final ModConfigSpec.IntValue SOLID_COLOR;
    public static final ModConfigSpec.IntValue CANDIDATE_COLOR;
    public static final ModConfigSpec.IntValue UNSTABLE_CANDIDATE_COLOR;
    private static final ModConfigSpec SPEC;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.push("items").push("wrench").push("overlay");
        SOLID_RADIUS = builder.comment("Maximum solid-link endpoint distance from the player, in blocks. Zero hides solid links.")
                .defineInRange("solidRadius", WrenchNetwork.LINK_SYNC_RADIUS, 0, WrenchNetwork.LINK_SYNC_RADIUS);
        MAX_SOLID_LINKS = builder.comment("Maximum number of solid links to show. Zero hides solid links.")
                .defineInRange("maxSolidLinks", WrenchNetwork.MAX_SYNCED_LINKS, 0, WrenchNetwork.MAX_SYNCED_LINKS);
        SEARCH_INTERVAL = builder.comment("Ticks between prediction searches while aiming at the same block.")
                .defineInRange("searchInterval", 5, 1, 200);
        MAX_CANDIDATES = builder.comment("Maximum number of predicted links per target. Zero disables prediction searches.")
                .defineInRange("maxCandidates", 16, 0, 64);
        LINGER_TICKS = builder.comment("Ticks to keep a prediction after looking away, before it fades.")
                .defineInRange("lingerTicks", 40, 0, 200);
        DASH_INTERVAL = builder.comment("Length of one prediction dash and its following gap, in blocks.")
                .defineInRange("dashInterval", 0.32, 0.16, 4.0);
        SOLID_COLOR = builder.comment("Solid link color as a packed 24-bit RGB integer. Default: 0x53EED6.")
                .defineInRange("solidColor", 0x53EED6, 0, 0xFFFFFF);
        CANDIDATE_COLOR = builder.comment("Prediction color as a packed 24-bit RGB integer. Default: 0xB7C9F5.")
                .defineInRange("candidateColor", 0xB7C9F5, 0, 0xFFFFFF);
        UNSTABLE_CANDIDATE_COLOR = builder.comment("Prediction color for links visible in only one direction, as a packed 24-bit RGB integer. Default: 0xFFE66D.")
                .defineInRange("unstableCandidateColor", 0xFFE66D, 0, 0xFFFFFF);
        builder.pop(3);
        SPEC = builder.build();
    }

    private ClientConfig() {
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, SPEC);
    }
}
