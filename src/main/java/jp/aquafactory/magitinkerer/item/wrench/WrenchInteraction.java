package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.stln.magitech.Magitech;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
public final class WrenchInteraction {
    public static final TagKey<Block> WRENCH_PICKUP = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "wrench_pickup"));

    private WrenchInteraction() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void useTaggedWrench(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (event.getUseItem() == TriState.FALSE || event.getUseBlock() == TriState.FALSE
                || !stack.is(Tags.Items.TOOLS_WRENCH) || isMagiWrench(stack)) {
            return;
        }
        var context = new UseOnContext(event.getEntity(), event.getHand(), event.getHitVec());
        InteractionResult result = use(stack, context);
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    public static boolean isHeld(Player player) {
        return isMagiWrench(player.getItemInHand(InteractionHand.MAIN_HAND))
                || isMagiWrench(player.getItemInHand(InteractionHand.OFF_HAND));
    }

    static boolean isMagiWrench(ItemStack stack) {
        return stack.is(ItemRegistry.WRENCH.get()) || stack.is(ItemRegistry.BATTLE_WRENCH.get());
    }

    static InteractionResult use(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        var level = context.getLevel();
        var pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        boolean remove = player.isSecondaryUseActive();
        if (!isMagiWrench(stack)
                && (remove || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Magitech.MOD_ID))) {
            return InteractionResult.PASS;
        }
        if (remove ? !state.is(WRENCH_PICKUP) : !WrenchRotation.supports(state)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer serverPlayer)
                || !server.mayInteract(serverPlayer, pos)) {
            return InteractionResult.FAIL;
        }
        var parts = WrenchStructure.resolve(server, pos, state);
        if (parts.isEmpty()) {
            return InteractionResult.FAIL;
        }
        boolean changed = remove
                ? WrenchRemoval.remove(server, serverPlayer, parts)
                : WrenchRotation.rotate(server, serverPlayer, parts, context.getClickedFace());
        return changed ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }
}
