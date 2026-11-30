package jp.aquafactory.magitinkerer.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WrenchContent {
    public static final int LINK_SYNC_RADIUS = 32;
    public static final int MAX_SYNCED_LINKS = 64;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MagiTinkerer.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, MagiTinkerer.MOD_ID);
    public static final DeferredItem<MagiWrenchItem> WRENCH = ITEMS.registerItem("magi_wrench", MagiWrenchItem::new);
    public static final DeferredHolder<SoundEvent, SoundEvent> WRENCH_ROTATE =
            SOUNDS.register("wrench_rotate", SoundEvent::createVariableRangeEvent);
    public static final TagKey<Block> WRENCH_PICKUP = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "wrench_pickup"));

    private WrenchContent() {
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        SOUNDS.register(bus);
        bus.addListener(WrenchNetwork::register);
    }

    public static boolean isHeld(Player player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(WRENCH.get())
                || player.getItemInHand(InteractionHand.OFF_HAND).is(WRENCH.get());
    }
}
