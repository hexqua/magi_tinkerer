package jp.aquafactory.magitinkerer.item.staffbelt;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.stln.magitech.content.entity.status.AttributeInit;
import net.stln.magitech.data.DataAttachmentInit;
import net.stln.magitech.effect.sound.SoundHelper;
import net.stln.magitech.feature.magic.MagicPerformanceHelper;
import net.stln.magitech.feature.magic.charge.ChargeData;
import net.stln.magitech.feature.magic.spell.Spell;
import net.stln.magitech.helper.ComponentHelper;
import net.stln.magitech.helper.CuriosHelper;
import org.jetbrains.annotations.Nullable;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
public final class StaffBeltCharge {
    private static final int FINISH_REMAINING_TICKS = 2;
    private static final Map<ServerPlayer, Charge> ACTIVE = new IdentityHashMap<>();

    private StaffBeltCharge() {
    }

    static boolean isCharging(ServerPlayer player) {
        return ACTIVE.containsKey(player);
    }

    public static boolean ownsCharge(ServerPlayer player) {
        Charge charge = ACTIVE.get(player);
        return charge != null && player.getData(DataAttachmentInit.SPELL_CHARGE) == charge.data;
    }

    static boolean start(ServerPlayer player, ItemStack belt, @Nullable InteractionHand hand, ItemStack staff,
                         ItemStack threadbound, int selected, Spell spell) {
        return withStaff(player, hand, staff, () -> {
            ServerLevel level = player.serverLevel();
            if (!spell.canCast(level, player, staff)) {
                return false;
            }
            int duration = Math.max(1, (int) MagicPerformanceHelper.getEffectiveChargeTime(player, staff, spell));
            float chargeSpeed = MagicPerformanceHelper.getEffectiveSpellProperty(
                    player, staff, 0, 1, AttributeInit.CHARGE_SPEED);
            int baseDuration = spell.getConfig().chargeTime().orElseThrow();
            // 遅い杖では Magitech と同じく、溜め音をチャージ完了に合わせて遅らせる。
            int soundDelay = (int) Math.clamp(Math.round((double) baseDuration / chargeSpeed) - baseDuration,
                    0, Math.max(0, duration - FINISH_REMAINING_TICKS));
            var source = new Source(level, belt, hand, staff, belt.get(ItemRegistry.STORED_STAFF),
                    threadbound, selected, spell);
            var data = ChargeData.of(spell, duration);
            ACTIVE.put(player, new Charge(source, data, soundDelay));
            player.setData(DataAttachmentInit.SPELL_CHARGE, data);
            SoundHelper.broadcastSound(level, player, spell.getConfig().castSound());
            if (soundDelay == 0) {
                spell.getConfig().chargeSound().ifPresent(sound -> SoundHelper.broadcastSound(
                        level, player.position(), sound.get(), SoundHelper.getSoundSource(player), 1.0F, chargeSpeed));
            }
            spell.castSpell(level, player, staff, hand);
            StaffBeltNetwork.sendChargeEffect(player, StaffBeltNetwork.ChargePhase.START, spell, staff, hand);
            return true;
        });
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Charge charge = ACTIVE.get(player);
        if (charge == null) {
            return;
        }
        Source source = charge.source;
        if (!ownsCharge(player) || !source.isValid(player)) {
            cancel(player);
        } else if (charge.data.charge().remaining() <= FINISH_REMAINING_TICKS) {
            finish(player, source);
        } else {
            charge.data = charge.data.tick();
            player.setData(DataAttachmentInit.SPELL_CHARGE, charge.data);
            if (charge.data.charge().progress() == charge.soundDelay) {
                SoundHelper.broadcastSound(source.level, player, source.spell.getConfig().chargeSound());
            }
        }
    }

    private static void finish(ServerPlayer player, Source source) {
        boolean released = withStaff(player, source.hand, source.staff, () -> {
            if (!source.spell.canCast(source.level, player, source.staff)) {
                return false;
            }
            clear(player);
            StaffBeltNetwork.sendChargeEffect(player, StaffBeltNetwork.ChargePhase.FINISH,
                    source.spell, source.staff, source.hand);
            source.spell.end(source.level, player, source.staff, source.hand, false);
            StaffBeltCast.finishUse(player, source.belt, source.hand, source.staff);
            return true;
        });
        if (!released) {
            cancel(player);
        }
    }

    public static void cancel(ServerPlayer player) {
        if (clear(player) != null) {
            StaffBeltNetwork.sendChargeCancel(player);
        }
    }

    private static @Nullable Charge clear(ServerPlayer player) {
        boolean owned = ownsCharge(player);
        Charge charge = ACTIVE.remove(player);
        if (owned) {
            player.setData(DataAttachmentInit.SPELL_CHARGE, ChargeData.empty());
        }
        return charge;
    }

    private static boolean withStaff(ServerPlayer player, @Nullable InteractionHand hand, ItemStack staff,
                                     BooleanSupplier action) {
        return hand == null ? StaffBeltPerformance.withStaff(player, staff, action) : action.getAsBoolean();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            cancel(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clear(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : List.copyOf(ACTIVE.keySet())) {
            if (player.serverLevel().getServer() == event.getServer()) {
                clear(player);
            }
        }
    }

    private record Source(ServerLevel level, ItemStack belt, @Nullable InteractionHand hand, ItemStack staff,
                          @Nullable ItemContainerContents storedStaff, ItemStack threadbound, int selected, Spell spell) {
        boolean isValid(ServerPlayer player) {
            if (player.serverLevel() != level || !StaffBeltCast.canUseBelt(player)
                    || StaffBeltCast.findEquippedBelt(player) != belt || StaffBeltCast.castingHand(player) != hand
                    || ComponentHelper.isBroken(staff) || staff.isEmpty()) {
                return false;
            }
            if (hand == null ? belt.get(ItemRegistry.STORED_STAFF) != storedStaff : player.getItemInHand(hand) != staff) {
                return false;
            }
            var spells = ComponentHelper.getSpells(threadbound);
            return CuriosHelper.getThreadBoundStack(player).orElse(ItemStack.EMPTY) == threadbound
                    && spells.selected() == selected && selected < spells.spells().size()
                    && spells.getSelectedSpell() == spell;
        }
    }

    private static final class Charge {
        private final Source source;
        private final int soundDelay;
        private ChargeData data;

        private Charge(Source source, ChargeData data, int soundDelay) {
            this.source = source;
            this.data = data;
            this.soundDelay = soundDelay;
        }
    }
}
