package jp.aquafactory.magitinkerer.config;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public final class ServerConfig {
    private static final ModConfigSpec.ConfigValue<List<? extends String>> THREAD_DIMENSIONS;
    private static final ModConfigSpec SPEC;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.push("items").push("signumThread");
        THREAD_DIMENSIONS = builder.comment("Dimensions in which the Light-Thread of Signum can be used.")
                .defineListAllowEmpty("allowedDimensions", List.of("minecraft:overworld", "minecraft:the_end"),
                        () -> "minecraft:overworld", value -> value instanceof String id && ResourceLocation.tryParse(id) != null);
        builder.pop(2);
        SPEC = builder.build();
    }

    private ServerConfig() {
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
    }

    public static boolean allowsThread(ResourceLocation dimension) {
        return THREAD_DIMENSIONS.get().stream().map(ResourceLocation::parse).anyMatch(dimension::equals);
    }
}
