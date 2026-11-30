package jp.aquafactory.magitinkerer.wrench;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.stln.magitech.content.item.tooltip_item.TooltipTextItem;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public final class MagiWrenchItem extends TooltipTextItem {
    public MagiWrenchItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, @NotNull TooltipContext context, List<Component> tooltip,
                                @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.hint.item.magitinkerer.magi_wrench").withColor(0xC0C0C0));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    @Override
    public @NotNull InteractionResult onItemUseFirst(@NotNull ItemStack stack, @NotNull UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        var level = context.getLevel();
        var pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        boolean remove = player.isSecondaryUseActive();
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
