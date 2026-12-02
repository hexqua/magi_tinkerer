package jp.aquafactory.magitinkerer.client.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltItem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import org.jetbrains.annotations.NotNull;

public record StaffBeltTooltip(StaffBeltItem.StaffTooltip tooltip) implements ClientTooltipComponent {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "textures/gui/tooltip_slot.png");
    private static final int TEXTURE_SIZE = 64;
    private static final int SLOT_SIZE = 22;
    private static final int ICON_OFFSET = 3;
    private static final int BOTTOM_PADDING = 4;

    public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(StaffBeltItem.StaffTooltip.class, StaffBeltTooltip::new);
    }

    @Override
    public int getWidth(@NotNull Font font) {
        return SLOT_SIZE;
    }

    @Override
    public int getHeight() {
        return SLOT_SIZE + BOTTOM_PADDING;
    }

    @Override
    public void renderImage(@NotNull Font font, int x, int y, @NotNull GuiGraphics graphics) {
        graphics.blit(TEXTURE, x, y, 0, 0, SLOT_SIZE, SLOT_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
        graphics.renderItem(tooltip.staff(), x + ICON_OFFSET, y + ICON_OFFSET);
        graphics.renderItemDecorations(font, tooltip.staff(), x + ICON_OFFSET, y + ICON_OFFSET);
    }
}
