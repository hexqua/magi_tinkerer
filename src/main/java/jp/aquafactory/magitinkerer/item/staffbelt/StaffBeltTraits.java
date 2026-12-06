package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.stln.magitech.content.item.component.ComponentInit;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolItem;
import net.stln.magitech.feature.tool.trait.TraitHelper;
import net.stln.magitech.feature.tool.trait.TraitInit;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
public final class StaffBeltTraits {
    private StaffBeltTraits() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        var level = player.level();
        if (!player.isAlive() || player.isSpectator() || (level.isClientSide && !player.isLocalPlayer())) {
            return;
        }

        var belt = StaffBeltCast.findEquippedBelt(player);
        var staff = StaffBeltItem.storedStaff(belt);
        boolean crouching = player.isCrouching();
        int damage = staff.getDamageValue();
        if ((!crouching && damage == 0) || !StaffBeltItem.isAssembledStaff(staff)) {
            return;
        }

        var properties = SynthesisedToolItem.getUpgradedProperties(staff);
        for (var instance : TraitHelper.getTrait(staff)) {
            var trait = instance.trait();
            if (trait == TraitInit.ENDER_DRAW.get() && crouching) {
                trait.handTick(player, level, staff, instance.level(), properties, true);
            } else if (trait == TraitInit.GROWTH.get() && damage > 0 && staff.getMaxDamage() > 0) {
                // 詠唱中に収納データを書き換えると杖の交換として扱われるため、成長特性の回復は詠唱中は意図的に落とす.
                if (player instanceof ServerPlayer serverPlayer && StaffBeltHeldCast.isUsingStoredStaff(serverPlayer, belt)) {
                    continue;
                }
                trait.inventoryTick(player, level, staff, instance.level(), properties, true);
            }
        }

        if (!level.isClientSide && staff.getDamageValue() < damage) {
            staff.set(ComponentInit.BROKEN_COMPONENT, staff.getDamageValue() + 1 >= staff.getMaxDamage());
            StaffBeltItem.store(belt, staff);
        }
    }
}
