package jp.aquafactory.magitinkerer.wrench;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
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
        return WrenchInteraction.use(stack, context);
    }
}
