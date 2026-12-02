package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.stln.magitech.content.item.tool.toolitem.SpellCasterItem;
import net.stln.magitech.content.item.tool.toolitem.StaffItem;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolItem;
import net.stln.magitech.content.item.tool.toolitem.WandItem;
import net.stln.magitech.content.item.tooltip_item.TooltipTextItem;
import net.stln.magitech.feature.element.Element;
import net.stln.magitech.feature.tool.property.ToolPropertyInit;
import net.stln.magitech.helper.ComponentHelper;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

public final class StaffBeltItem extends TooltipTextItem {
    public static final String CAST_KEY = "key.magitinkerer.cast_from_belt";
    private static final String DESCRIPTION = "item.magitinkerer.isolated_staff_cast_belt.desc_";
    private static final int DESCRIPTION_COLOR = 0xC0C0C0;
    static final int BROKEN_COLOR = 0xFF8080;

    public StaffBeltItem(Properties properties) {
        super(properties);
    }

    public static boolean isStaff(ItemStack stack) {
        return stack.getItem() instanceof WandItem || stack.getItem() instanceof StaffItem;
    }

    public static boolean isAssembledStaff(ItemStack stack) {
        return isStaff(stack) && stack.getCount() == 1
                && ComponentHelper.getPartMaterials(stack).size()
                == ((SpellCasterItem) stack.getItem()).getToolType().parts().size();
    }

    public static ItemStack storedStaff(ItemStack belt) {
        return belt.getOrDefault(ItemRegistry.STORED_STAFF, ItemContainerContents.EMPTY).copyOne();
    }

    static void store(ItemStack belt, ItemStack staff) {
        if (staff.isEmpty()) {
            belt.remove(ItemRegistry.STORED_STAFF);
        } else {
            belt.set(ItemRegistry.STORED_STAFF, ItemContainerContents.fromItems(List.of(staff)));
        }
    }

    @Override
    public boolean overrideStackedOnOther(@NotNull ItemStack belt, @NotNull Slot slot, @NotNull ClickAction action,
                                          @NotNull Player player) {
        if (action != ClickAction.SECONDARY || belt.getCount() != 1 || !slot.isActive() || slot.isFake()) {
            return false;
        }
        ItemStack staff = storedStaff(belt);
        if (slot.getItem().isEmpty()) {
            if (!staff.isEmpty() && slot.allowModification(player) && slot.safeInsert(staff).isEmpty()) {
                store(belt, ItemStack.EMPTY);
            }
        } else if (staff.isEmpty() && isStaff(slot.getItem())) {
            store(belt, slot.safeTake(1, 1, player));
        }
        return true;
    }

    @Override
    public boolean overrideOtherStackedOnMe(@NotNull ItemStack belt, @NotNull ItemStack carried, @NotNull Slot slot,
                                            @NotNull ClickAction action, @NotNull Player player,
                                            @NotNull SlotAccess access) {
        if (action != ClickAction.SECONDARY || belt.getCount() != 1 || !slot.isActive() || slot.isFake()
                || !slot.allowModification(player)) {
            return false;
        }
        ItemStack staff = storedStaff(belt);
        if (carried.isEmpty()) {
            if (!staff.isEmpty() && access.set(staff)) {
                store(belt, ItemStack.EMPTY);
            }
        } else if (staff.isEmpty() && isStaff(carried)) {
            store(belt, carried.split(1));
        }
        return true;
    }

    @Override
    public @NotNull Optional<TooltipComponent> getTooltipImage(@NotNull ItemStack stack) {
        ItemStack staff = storedStaff(stack);
        return staff.isEmpty() ? Optional.empty() : Optional.of(new StaffTooltip(staff));
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        tooltip.add(Component.translatable(DESCRIPTION + "1").withColor(DESCRIPTION_COLOR));
        tooltip.add(Component.translatable(DESCRIPTION + "2", Component.keybind(CAST_KEY).withStyle(ChatFormatting.AQUA))
                .withColor(DESCRIPTION_COLOR));
        tooltip.add(Component.translatable(DESCRIPTION + "3").withColor(DESCRIPTION_COLOR));
        ItemStack staff = storedStaff(stack);
        if (!staff.isEmpty()) {
            tooltip.add(Component.empty());
            tooltip.add(staffInfo(staff));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }

    private static Component staffInfo(ItemStack staff) {
        var properties = SynthesisedToolItem.getUpgradedProperties(staff);
        var elementalPower = ToolPropertyInit.ELEMENTAL_POWER.get();
        Element element = elementalPower.getElement(properties.getOrId(elementalPower));
        int manaColor = Element.MANA.getTextColor().getRGB();
        int maxDamage = staff.getMaxDamage();
        if (maxDamage == 0) {
            maxDamage = properties.getOrId(ToolPropertyInit.DURABILITY.get()).intValue();
        }
        // Magitech の杖は破損後もアイテムが残るため、耐久の表示は最大ダメージより 1 少ない。
        int maximum = Math.max(0, maxDamage - 1);
        int remaining = ComponentHelper.isBroken(staff) ? 0 : Math.max(0, maximum - staff.getDamageValue());
        return Component.translatable("item.magitinkerer.isolated_staff_cast_belt.item_info",
                staff.getHoverName().copy().withColor(element.getTextColor().getRGB()),
                Component.literal(Integer.toString(remaining)).withColor(remaining == 0 ? BROKEN_COLOR : manaColor),
                Component.literal(Integer.toString(maximum)).withColor(manaColor)).withColor(DESCRIPTION_COLOR);
    }

    public record StaffTooltip(ItemStack staff) implements TooltipComponent {
    }
}
