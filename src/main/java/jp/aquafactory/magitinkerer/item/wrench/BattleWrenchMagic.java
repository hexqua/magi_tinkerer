package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.stln.magitech.content.entity.status.AttributeInit;
import net.stln.magitech.content.item.tool.toolitem.SpellCasterItem;
import net.stln.magitech.content.sound.SoundInit;
import net.stln.magitech.feature.element.Element;
import net.stln.magitech.feature.tool.property.ToolPropertyInit;
import net.stln.magitech.feature.tool.tool_type.ToolTypeInit;
import net.stln.magitech.helper.CombatHelper;
import net.stln.magitech.helper.DataMapHelper;
import org.jetbrains.annotations.Nullable;

public final class BattleWrenchMagic {
    public static final ResourceKey<DamageType> BURST = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "battle_wrench_burst"));
    private static final float BASE_COST_KJ = 10;
    private static final float BASE_DAMAGE = 5;

    private BattleWrenchMagic() {}

    static Performance performance(@Nullable Player player) {
        if (player == null) {
            return new Performance(BASE_COST_KJ, BASE_DAMAGE);
        }
        double efficiency = withoutWands(player, AttributeInit.MANA_EFFICIENCY, ToolPropertyInit.MANA_EFFICIENCY.getId());
        double power = withoutWands(player, AttributeInit.SPELL_POWER, ToolPropertyInit.POWER.getId());
        double hollowPower = withoutWands(player, AttributeInit.HOLLOW_SPELL_POWER, ToolPropertyInit.ELEMENTAL_POWER.getId());
        float damage = (float) (BASE_DAMAGE * (power + hollowPower - 1));
        return new Performance((float) (BASE_COST_KJ / efficiency), Float.isFinite(damage) ? damage : 0);
    }

    private static double withoutWands(Player player, Holder<Attribute> attribute, ResourceLocation property) {
        var equipped = player.getAttribute(attribute);
        if (equipped == null) {
            return attribute.value().getDefaultValue();
        }

        // 杖を持ち替えた直後、装備属性の更新を待つ間にも Magitech の杖補正が残る。
        var wandId = property.withPrefix(ToolTypeInit.WAND.getId().getPath() + "_");
        var staffId = property.withPrefix(ToolTypeInit.STAFF.getId().getPath() + "_");
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (!(main.getItem() instanceof SpellCasterItem) && !(off.getItem() instanceof SpellCasterItem)
                && !equipped.hasModifier(wandId) && !equipped.hasModifier(staffId)) {
            return equipped.getValue();
        }

        // 加算・乗算と属性範囲の適用順を保つため、実際の装備属性は変更せずコピーで再計算する。
        var filtered = new AttributeInstance(attribute, ignored -> {});
        filtered.replaceFrom(equipped);
        filtered.removeModifier(wandId);
        filtered.removeModifier(staffId);
        removeWandModifiers(main, EquipmentSlot.MAINHAND, attribute, filtered);
        removeWandModifiers(off, EquipmentSlot.OFFHAND, attribute, filtered);
        return filtered.getValue();
    }

    private static void removeWandModifiers(ItemStack stack, EquipmentSlot slot, Holder<Attribute> attribute,
                                            AttributeInstance filtered) {
        if (stack.getItem() instanceof SpellCasterItem) {
            stack.forEachModifier(slot, (key, modifier) -> {
                if (key.equals(attribute)) {
                    filtered.removeModifier(modifier.id());
                }
            });
        }
    }

    static void burst(ServerLevel level, Player attacker, Vec3 center, Performance performance) {
        var source = attacker.damageSources().source(BURST, attacker);
        var targets = CombatHelper.getLivingEntitiesInBox(level, attacker, center, new Vec3(2, 2, 2));
        for (LivingEntity target : targets) {
            if (isExcludedTarget(target) || !target.isAlive()
                    || (target instanceof Player player && !player.canHarmPlayer(attacker))) {
                continue;
            }
            float damage = performance.damage() * DataMapHelper.getElementMultiplier(target, Element.HOLLOW);
            if (damage > 0 && Float.isFinite(damage)) {
                target.hurt(source, damage);
            }
        }
        WrenchNetwork.sendBurst(level, center);
        level.playSound(null, center.x, center.y, center.z, SoundInit.NULLIXIS.get(),
                SoundSource.PLAYERS, 1, 1);
    }

    static boolean isExcludedTarget(LivingEntity entity) {
        return !entity.isAttackable() || entity.isSpectator() || entity instanceof ArmorStand;
    }

    record Performance(float costKj, float damage) {
        long costJoules() {
            return (long) Math.ceil(costKj * 1000.0);
        }

        boolean canFire() {
            return damage > 0 && Float.isFinite(costKj) && costKj > 0 && costKj * 1000.0 < Long.MAX_VALUE;
        }
    }
}
