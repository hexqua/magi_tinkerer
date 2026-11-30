package jp.aquafactory.magitinkerer.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.stln.magitech.Magitech;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
final class WrenchInteraction {
    private WrenchInteraction() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void useTaggedWrench(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (event.getUseItem() == TriState.FALSE || event.getUseBlock() == TriState.FALSE
                || !stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(WrenchContent.WRENCH.get())) {
            return;
        }
        var context = new UseOnContext(event.getEntity(), event.getHand(), event.getHitVec());
        InteractionResult result = use(stack, context);
        if (result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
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
        if (!stack.is(WrenchContent.WRENCH.get())
                && (remove || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals(Magitech.MOD_ID))) {
            return InteractionResult.PASS;
        }
        if (remove ? !state.is(WrenchContent.WRENCH_PICKUP) : !WrenchRotation.supports(state)) {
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
