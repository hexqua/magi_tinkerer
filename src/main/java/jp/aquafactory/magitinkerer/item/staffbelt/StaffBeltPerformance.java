package jp.aquafactory.magitinkerer.item.staffbelt;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.stln.magitech.MagitechRegistries;
import net.stln.magitech.content.item.tool.toolitem.SpellCasterItem;
import net.stln.magitech.feature.tool.property.AttributeToolProperty;
import net.stln.magitech.feature.tool.trait.TraitHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public final class StaffBeltPerformance {
    private static final ThreadLocal<Projection> ACTIVE = new ThreadLocal<>();

    private StaffBeltPerformance() {
    }

    public static boolean withStaff(Player player, ItemStack staff, BooleanSupplier action) {
        var caster = (SpellCasterItem) staff.getItem();
        var properties = caster.getAppliedProperties(player, player.level(), staff);
        var modifiers = new ArrayList<ItemAttributeModifiers.Entry>();
        var toolType = MagitechRegistries.TOOL_TYPE.getKey(caster.getToolType());
        properties.getValues().forEach((property, value) -> {
            if (!(property instanceof AttributeToolProperty<?> attributeProperty) || toolType == null || value == null) {
                return;
            }
            var propertyId = MagitechRegistries.TOOL_PROPERTY.getKey(property);
            if (propertyId == null) {
                return;
            }
            var attribute = attributeProperty.getAttribute(properties);
            if (attribute == null || !attribute.isBound()) {
                return;
            }
            var id = propertyId.withPrefix(toolType.getPath() + "_");
            modifiers.add(new ItemAttributeModifiers.Entry(attribute,
                    new AttributeModifier(id, attributeProperty.apply(properties), AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND));
        });
        TraitHelper.getTrait(staff).forEach(instance -> instance.trait()
                .modifyAttribute(player, player.level(), staff, instance.level(), properties, modifiers));

        Projection previous = ACTIVE.get();
        ACTIVE.set(new Projection(player, staff, modifiers));
        try {
            return action.getAsBoolean();
        } finally {
            if (previous == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(previous);
            }
        }
    }

    public static @Nullable Double getAttributeValue(LivingEntity caster, @Nullable ItemStack staff,
                                                     Holder<Attribute> attribute) {
        Projection projection = ACTIVE.get();
        if (projection == null || projection.player() != caster || projection.staff() != staff) {
            return null;
        }
        AttributeInstance original = caster.getAttribute(attribute);
        if (original == null) {
            return null;
        }
        var effective = new AttributeInstance(attribute, ignored -> {});
        effective.replaceFrom(original);
        // 持ち替え直後に装備属性へ残っている杖・大杖の補正を除く。
        for (AttributeModifier modifier : original.getModifiers()) {
            if (isHeldStaffProperty(modifier.id())) {
                effective.removeModifier(modifier.id());
            }
        }
        for (var entry : projection.modifiers()) {
            if (entry != null && attribute.equals(entry.attribute()) && entry.modifier() != null) {
                effective.addOrUpdateTransientModifier(entry.modifier());
            }
        }
        return effective.getValue();
    }

    private static boolean isHeldStaffProperty(ResourceLocation id) {
        String path = id.getPath();
        if (!path.startsWith("wand_") && !path.startsWith("staff_")) {
            return false;
        }
        return MagitechRegistries.TOOL_PROPERTY.containsKey(id.withPath(path.substring(path.indexOf('_') + 1)));
    }

    private record Projection(Player player, ItemStack staff, List<ItemAttributeModifiers.Entry> modifiers) {
    }
}
