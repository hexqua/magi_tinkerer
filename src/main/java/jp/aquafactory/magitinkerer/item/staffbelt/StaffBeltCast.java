package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.mixin.staffbelt.SynthesisedToolItemAccessor;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.stln.magitech.Magitech;
import net.stln.magitech.content.item.tool.ToolBeltItem;
import net.stln.magitech.content.item.tool.toolitem.SpellCasterItem;
import net.stln.magitech.data.DataAttachmentInit;
import net.stln.magitech.feature.magic.spell.ISpell;
import net.stln.magitech.feature.magic.spell.Spell;
import net.stln.magitech.feature.tool.trait.TraitHelper;
import net.stln.magitech.helper.ComponentHelper;
import net.stln.magitech.helper.CuriosHelper;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

public final class StaffBeltCast {
    private static final String MESSAGE_PREFIX = "message.magitinkerer.isolated_staff_cast_belt.";

    private StaffBeltCast() {
    }

    public static ItemStack findEquippedBelt(Player player) {
        var stacks = equippedBelts(player);
        if (stacks == null) {
            return ItemStack.EMPTY;
        }
        ItemStack first = ItemStack.EMPTY;
        for (int index = 0; index < stacks.getSlots(); index++) {
            ItemStack equipped = stacks.getStackInSlot(index);
            if (equipped.getItem() instanceof ToolBeltItem) {
                return ItemStack.EMPTY;
            }
            if (first.isEmpty() && equipped.is(ItemRegistry.ISOLATED_STAFF_CAST_BELT.get())) {
                first = equipped;
            }
        }
        return first;
    }

    static @Nullable IDynamicStackHandler equippedBelts(Player player) {
        return CuriosApi.getCuriosInventory(player).flatMap(inventory -> inventory.getStacksHandler("belt"))
                .map(ICurioStacksHandler::getStacks).orElse(null);
    }

    public static boolean tryCast(ServerPlayer player) {
        if (!canUseBelt(player) || StaffBeltHeldCast.isActive(player)
                || player.getData(DataAttachmentInit.SPELL_CHARGE).charge().remaining() > 0) {
            return false;
        }
        ItemStack belt = findEquippedBelt(player);
        if (belt.isEmpty()) {
            return false;
        }
        InteractionHand hand = castingHand(player);
        ItemStack staff = hand == null ? prepareStoredStaff(player, belt) : player.getItemInHand(hand);
        if (staff.isEmpty() || (hand != null && !hasValidParts(staff))) {
            return false;
        }
        SpellCasterItem caster = (SpellCasterItem) staff.getItem();
        if (ComponentHelper.isBroken(staff)) {
            String message = hand == null ? "cant_cast_by_broken" : "cant_cast_by_broken_hand";
            player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + message, staff.getHoverName())
                    .withColor(StaffBeltItem.BROKEN_COLOR), true);
            return false;
        }
        if (staff.getMaxDamage() == 0) {
            return false;
        }

        ItemStack threadbound = CuriosHelper.getThreadBoundStack(player).orElse(ItemStack.EMPTY);
        if (threadbound.isEmpty()) {
            return false;
        }
        var spells = ComponentHelper.getSpells(threadbound);
        if (spells.selected() < 0 || spells.selected() >= spells.spells().size()) {
            return false;
        }
        ISpell spell = spells.getSelectedSpell();
        var config = spell.getConfig();
        if (config.continuous() && config.hasCharge()) {
            player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + "not_support_spell", spell.getName())
                    .withColor(StaffBeltItem.BROKEN_COLOR), true);
            return false;
        }
        if (config.continuous() || config.hasCharge()) {
            return spell instanceof Spell heldSpell && Magitech.MOD_ID.equals(spell.getId().getNamespace())
                    && StaffBeltHeldCast.start(player, belt, hand, staff, threadbound, spells.selected(), heldSpell);
        }
        if (hand != null) {
            return caster.use(player.level(), player, hand).getResult().consumesAction();
        }

        // 収納から取り出したコピーを消耗させてベルトに書き戻す。
        return StaffBeltPerformance.withStaff(player, staff, () -> {
            var level = player.serverLevel();
            if (!spell.canCast(level, player, staff)) {
                return false;
            }
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new StaffBeltNetwork.CastEffect(player.getId(), spell, staff.copy()));
            spell.cast(level, player, staff, null, false);
            finishUse(player, belt, null, staff);
            return true;
        });
    }

    public static ItemStack findUsableStoredStaff(Player player) {
        ItemStack staff = prepareStoredStaff(player, findEquippedBelt(player));
        return staff.getMaxDamage() > 0 && !ComponentHelper.isBroken(staff) ? staff : ItemStack.EMPTY;
    }

    private static ItemStack prepareStoredStaff(Player player, ItemStack belt) {
        if (belt.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack staff = StaffBeltItem.storedStaff(belt);
        if (!hasValidParts(staff)) {
            return ItemStack.EMPTY;
        }
        if (staff.getMaxDamage() == 0) {
            SpellCasterItem caster = (SpellCasterItem) staff.getItem();
            // 組み立て直後に収納した杖には、通常のインベントリ tick による初期化が走っていない。
            caster.reloadComponent(player, player.level(), staff);
            // 初回は最大耐久が設定される前の値で破損を判定するため、設定後の値で更新する。
            caster.reloadComponent(player, player.level(), staff);
        }
        return staff;
    }

    private static boolean hasValidParts(ItemStack staff) {
        return StaffBeltItem.isStaff(staff) && staff.getCount() == 1
                && ComponentHelper.getPartMaterials(staff).size()
                == ((SpellCasterItem) staff.getItem()).getToolType().parts().size();
    }

    static boolean canUseBelt(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isUsingItem()
                && player.containerMenu == player.inventoryMenu;
    }

    static @Nullable InteractionHand castingHand(Player player) {
        return StaffBeltItem.isStaff(player.getMainHandItem()) ? InteractionHand.MAIN_HAND
                : StaffBeltItem.isStaff(player.getOffhandItem()) ? InteractionHand.OFF_HAND : null;
    }

    static void finishUse(ServerPlayer player, ItemStack belt, @Nullable InteractionHand hand, ItemStack staff) {
        applyCastTraits(player, staff);
        wearStaff(player, belt, hand, staff);
        awardCastStat(player, staff);
    }

    static void applyCastTraits(ServerPlayer player, ItemStack staff) {
        var caster = (SpellCasterItem) staff.getItem();
        var level = player.serverLevel();
        var properties = caster.getAppliedProperties(player, level, staff);
        TraitHelper.getTrait(staff).forEach(instance -> instance.trait()
                .onCastSpell(player, level, staff, instance.level(), properties));
    }

    static void awardCastStat(ServerPlayer player, ItemStack staff) {
        player.awardStat(Stats.ITEM_USED.get(staff.getItem()));
    }

    static void wearStaff(ServerPlayer player, ItemStack belt, @Nullable InteractionHand hand, ItemStack staff) {
        ((SynthesisedToolItemAccessor) staff.getItem()).magitinkerer$damage(staff, player, player.serverLevel());
        if (hand == null) {
            StaffBeltItem.store(belt, staff);
            if (ComponentHelper.isBroken(staff)) {
                player.displayClientMessage(Component.translatable(MESSAGE_PREFIX + "broken", staff.getHoverName())
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }
    }
}
