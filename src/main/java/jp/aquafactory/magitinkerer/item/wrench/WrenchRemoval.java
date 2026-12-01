package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.stln.magitech.content.block.CreativeManaSinkBlock;
import net.stln.magitech.content.block.CreativeManaSourceBlock;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
final class WrenchRemoval {
    private static final ThreadLocal<Removal> ACTIVE = new ThreadLocal<>();

    private WrenchRemoval() {
    }

    static boolean remove(ServerLevel level, ServerPlayer player, List<WrenchStructure> parts) {
        WrenchStructure root = parts.getFirst();
        var block = root.state().getBlock();
        if (ACTIVE.get() != null || (!player.isCreative()
                && (block instanceof CreativeManaSourceBlock || block instanceof CreativeManaSinkBlock))) {
            return false;
        }
        for (WrenchStructure part : parts) {
            if (!level.mayInteract(player, part.pos()) || player.blockActionRestricted(
                    level, part.pos(), player.gameMode.getGameModeForPlayer())) {
                return false;
            }
        }
        Removal removal = new Removal(player, level, parts, new ArrayList<>());
        ACTIVE.set(removal);
        try {
            // 下段以外は近傍更新で消えるので、破壊前に個別の保護判定も通す。
            for (int i = 1; i < parts.size(); i++) {
                WrenchStructure part = parts.get(i);
                if (CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player,
                        part.pos(), part.state()).isCanceled()) {
                    return false;
                }
            }
            for (WrenchStructure part : parts) {
                if (level.getBlockState(part.pos()) != part.state()) {
                    return false;
                }
            }
            if (!player.gameMode.destroyBlock(root.pos()) || level.getBlockState(root.pos()).is(block)) {
                return false;
            }
        } finally {
            ACTIVE.remove();
        }
        for (CapturedDrop drop : removal.drops()) {
            if (!drop.event().isCanceled()) {
                player.getInventory().placeItemBackInInventory(drop.stack());
            }
        }
        // 通常破壊と違いクライアント側で破壊を予測しないため、操作したプレイヤーにも通知する。
        player.connection.send(new ClientboundLevelEventPacket(
                LevelEvent.PARTICLES_DESTROY_BLOCK, root.pos(), Block.getId(root.state()), false));
        return true;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void allowHarvest(PlayerEvent.HarvestCheck event) {
        if (isRemoving(event.getEntity(), event.getLevel(), event.getPos(), event.getTargetBlock())) {
            event.setCanHarvest(true);
        }
    }

    static boolean isRemoving(LivingEntity player, BlockGetter level, BlockPos pos,
                              BlockState state) {
        Removal removal = ACTIVE.get();
        return removal != null && player == removal.player() && level == removal.level()
                && pos.equals(removal.root().pos()) && state == removal.root().state();
    }

    static boolean isRemovalPart(LivingEntity player, BlockGetter level, BlockPos pos, BlockState state) {
        Removal removal = ACTIVE.get();
        return removal != null && player == removal.player() && level == removal.level()
                && removal.parts().stream().anyMatch(part -> pos.equals(part.pos()) && state == part.state());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void collectBlockDrops(BlockDropsEvent event) {
        Removal removal = ACTIVE.get();
        if (removal != null && event.getBreaker() == removal.player() && event.getLevel() == removal.level()
                && event.getPos().equals(removal.root().pos()) && event.getState() == removal.root().state()
                && WrenchInteraction.isMagiWrench(event.getTool())) {
            event.getDrops().forEach(entity -> removal.drops().add(new CapturedDrop(event, entity.getItem())));
            event.getDrops().clear();
        }
    }

    private record Removal(ServerPlayer player, BlockGetter level, List<WrenchStructure> parts,
                           List<CapturedDrop> drops) {
        WrenchStructure root() {
            return parts.getFirst();
        }
    }

    private record CapturedDrop(BlockDropsEvent event, ItemStack stack) {
    }
}
