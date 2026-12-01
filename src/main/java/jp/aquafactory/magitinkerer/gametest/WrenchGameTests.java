package jp.aquafactory.magitinkerer.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Pair;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.block.mender.ManaDurumMenderBlockEntity;
import jp.aquafactory.magitinkerer.item.wrench.WrenchInteraction;
import jp.aquafactory.magitinkerer.item.wrench.WrenchLink;
import jp.aquafactory.magitinkerer.item.wrench.WrenchLinkIndex;
import jp.aquafactory.magitinkerer.registry.BlockRegistry;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.stln.magitech.content.block.BlockInit;
import net.stln.magitech.content.block.ThermalManaFurnaceBlock;
import net.stln.magitech.content.block.block_entity.ThermalManaFurnaceBlockEntity;
import net.stln.magitech.core.api.mana.ManaCapabilities;
import net.stln.magitech.core.api.mana.flow.network.ConnectionMode;
import net.stln.magitech.core.api.mana.flow.network.NetworkSnapshot;
import net.stln.magitech.core.api.mana.flow.network.NetworkTree;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

@GameTestHolder(MagiTinkerer.MOD_ID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused") // GameTest がアノテーションを使って実行する。
public final class WrenchGameTests {
    private static final BlockPos MACHINE = new BlockPos(8, 4, 8);
    private static final BlockPos PLAYER = new BlockPos(8, 4, 6);

    @GameTest(template = "gametest/combat_geometry")
    public static void creativeBattleWrenchDismantlesFurnaceAndRespectsBreakProtection(GameTestHelper helper) {
        var player = player(helper);
        player.setGameMode(GameType.CREATIVE);
        var wrench = new ItemStack(ItemRegistry.BATTLE_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        var block = BlockInit.THERMAL_MANA_FURNACE.get();
        placeFurnace(helper, player);
        helper.assertTrue(!player.gameMode.destroyBlock(helper.absolutePos(MACHINE)),
                "Normal creative block breaking should still be disabled while holding the battle wrench");

        player.setShiftKeyDown(true);
        var upper = MACHINE.above(2);
        var protectedPos = helper.absolutePos(upper);
        Consumer<BlockEvent.BreakEvent> protection = event -> {
            if (event.getPlayer() == player && event.getPos().equals(protectedPos)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, protection);
        try {
            helper.assertTrue(use(helper, player, upper, Direction.NORTH) == InteractionResult.FAIL,
                    "Dismantling should fail when a furnace part is protected");
            for (int i = 0; i < 3; i++) {
                helper.assertBlockPresent(block, MACHINE.above(i));
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(protection);
        }

        helper.assertTrue(use(helper, player, upper, Direction.NORTH).consumesAction(),
                "A creative player should be able to dismantle the furnace from its upper part");
        for (int i = 0; i < 3; i++) {
            helper.assertBlockPresent(Blocks.AIR, MACHINE.above(i));
        }
        helper.assertTrue(wrench.getDamageValue() == 0, "Dismantling should preserve durability");
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void battleWrenchRotatesAndDismantlesWithoutWear(GameTestHelper helper) {
        var player = player(helper);
        var wrench = new ItemStack(ItemRegistry.BATTLE_WRENCH.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        helper.assertTrue(wrench.is(Tags.Items.TOOLS_WRENCH) && WrenchInteraction.isHeld(player),
                "The battle wrench should join the wrench tag and enable the network overlay");
        helper.setBlock(MACHINE, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.assertTrue(use(helper, player, MACHINE, Direction.NORTH).consumesAction()
                        && helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "The battle wrench should rotate a supported vanilla furnace");
        helper.setBlock(MACHINE, BlockInit.MANA_VESSEL.get());
        player.setShiftKeyDown(true);
        helper.assertTrue(use(helper, player, MACHINE, Direction.UP).consumesAction()
                        && helper.getBlockState(MACHINE).isAir(),
                "Sneak-use should dismantle the supported machine");
        helper.assertTrue(wrench.getDamageValue() == 0, "Both tool actions should preserve durability");
        helper.assertTrue(player.getInventory().contains(new ItemStack(BlockInit.MANA_VESSEL.get())),
                "The dismantled vessel should go directly into the player's inventory");
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void wrenchRotatesHorizontalAndDirectionalBlocks(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(MACHINE, Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.assertTrue(use(helper, player, MACHINE, Direction.NORTH).consumesAction(), "Side click should rotate the furnace");
        helper.assertTrue(helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "Side click should rotate horizontally clockwise");
        use(helper, player, MACHINE, Direction.DOWN);
        helper.assertTrue(helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH,
                "Clicking the bottom should reverse horizontal rotation");

        helper.setBlock(MACHINE, Blocks.DISPENSER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
        use(helper, player, MACHINE, Direction.NORTH);
        helper.assertTrue(helper.getBlockState(MACHINE).getValue(BlockStateProperties.FACING) == Direction.SOUTH,
                "Clicking the front should reverse the dispenser");
        use(helper, player, MACHINE, Direction.UP);
        helper.assertTrue(helper.getBlockState(MACHINE).getValue(BlockStateProperties.FACING) == Direction.WEST,
                "Clicking a perpendicular face should rotate a directional block by 90 degrees");
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void commonWrenchTagOnlyEnablesMagitechRotation(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        var wrenchTag = Tags.Items.TOOLS_WRENCH;
        helper.assertTrue(player.getMainHandItem().is(wrenchTag), "The Magi Wrench must join the common wrench tag");

        var block = BlockInit.CHILLER.get();
        var north = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        helper.setBlock(MACHINE.above(), Blocks.AIR);
        helper.setBlock(MACHINE, north);
        block.setPlacedBy(helper.getLevel(), helper.absolutePos(MACHINE), north, player, ItemStack.EMPTY);
        var upper = helper.getBlockState(MACHINE.above());

        var tool = new ItemStack(Items.STICK);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        helper.assertTrue(!tool.is(wrenchTag), "The fixture must start outside the common wrench tag");
        use(helper, player, MACHINE.above(), Direction.EAST);
        helper.assertTrue(helper.getBlockState(MACHINE.above()) == upper, "An untagged tool must not rotate the machine");

        var items = BuiltInRegistries.ITEM;
        var originalTags = items.getTags().collect(Collectors.toMap(Pair::getFirst, pair -> pair.getSecond().stream().toList()));
        var testTags = new HashMap<>(originalTags);
        var wrenches = new ArrayList<>(originalTags.get(wrenchTag));
        wrenches.add(tool.getItemHolder());
        testTags.put(wrenchTag, wrenches);
        try {
            items.bindTags(testTags);
            helper.assertTrue(tool.is(wrenchTag) && !WrenchInteraction.isHeld(player),
                    "A tagged tool must not enable Magi Wrench connection visualization");
            player.setShiftKeyDown(true);
            use(helper, player, MACHINE.above(), Direction.EAST);
            player.setShiftKeyDown(false);
            helper.assertTrue(helper.getBlockState(MACHINE.above()) == upper,
                    "Sneak-use with a tagged tool must leave the machine in place");

            Consumer<PlayerInteractEvent.RightClickBlock> protection = event -> {
                if (event.getEntity() == player) {
                    event.setUseItem(TriState.FALSE);
                }
            };
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, protection);
            try {
                use(helper, player, MACHINE.above(), Direction.EAST);
                helper.assertTrue(helper.getBlockState(MACHINE.above()) == upper,
                        "Denying item use must prevent tagged wrench rotation");
            } finally {
                NeoForge.EVENT_BUS.unregister(protection);
            }

            helper.assertTrue(use(helper, player, MACHINE.above(), Direction.EAST).consumesAction(),
                    "A tagged tool should rotate the Magitech machine");
            helper.assertTrue(helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST
                            && helper.getBlockState(MACHINE.above()).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                    "A tagged tool should rotate both halves");

            var vanilla = Blocks.OBSERVER.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH);
            helper.setBlock(MACHINE.east(), vanilla);
            use(helper, player, MACHINE.east(), Direction.UP);
            helper.assertTrue(helper.getBlockState(MACHINE.east()) == vanilla,
                    "A tagged tool must not rotate vanilla blocks");
        } finally {
            items.bindTags(originalTags);
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void wrenchRotatesTwoBlockMachineFromEitherHalf(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(MACHINE.above(), Blocks.AIR);
        var block = BlockInit.CHILLER.get();
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        helper.setBlock(MACHINE, state);
        block.setPlacedBy(helper.getLevel(), helper.absolutePos(MACHINE), state, player, ItemStack.EMPTY);
        var entity = helper.getBlockEntity(MACHINE);
        Consumer<BlockEvent.EntityMultiPlaceEvent> protection = event -> {
            if (event.getEntity() == player) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, protection);
        try {
            helper.assertTrue(use(helper, player, MACHINE.above(), Direction.EAST) == InteractionResult.FAIL,
                    "A canceled multi-block change must reject rotation");
            helper.assertTrue(helper.getBlockEntity(MACHINE) == entity
                            && helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH
                            && helper.getBlockState(MACHINE.above()).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH,
                    "Cancellation must roll back both halves");
        } finally {
            NeoForge.EVENT_BUS.unregister(protection);
        }
        use(helper, player, MACHINE.above(), Direction.EAST);
        helper.assertTrue(helper.getBlockState(MACHINE.above()).getValue(BlockStateProperties.DOUBLE_BLOCK_HALF)
                == DoubleBlockHalf.UPPER && helper.getBlockEntity(MACHINE) == entity
                && helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST
                && helper.getBlockState(MACHINE.above()).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.EAST,
                "The upper click should rotate both halves without replacing the lower entity");
        use(helper, player, MACHINE, Direction.DOWN);
        helper.assertTrue(helper.getBlockState(MACHINE).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH
                && helper.getBlockState(MACHINE.above()).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH,
                "The lower click should rotate both halves back");
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void wrenchPreservesOperatingThermalManaFurnaceAcrossAllThreeParts(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ThermalManaFurnaceBlockEntity furnace = placeFurnace(helper, player);
        furnace.setMana(2_000);
        furnace.getItemHandler().setStackInSlot(ThermalManaFurnaceBlockEntity.FUEL_SLOT, new ItemStack(Items.COAL, 2));
        var saved = furnace.saveWithoutMetadata(helper.getLevel().registryAccess());
        saved.putInt("burn_time", 80);
        saved.putInt("burn_duration", 100);
        furnace.loadWithComponents(saved, helper.getLevel().registryAccess());
        var vessel = BlockInit.MANA_VESSEL.get().defaultBlockState();
        helper.setBlock(MACHINE.north(), vessel.setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        helper.setBlock(MACHINE.west(), vessel.setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        var level = helper.getLevel();
        var oldReceiver = level.getCapability(ManaCapabilities.MANA_CONTAINER, helper.absolutePos(MACHINE.north()), null);
        var newReceiver = level.getCapability(ManaCapabilities.MANA_CONTAINER, helper.absolutePos(MACHINE.west()), null);

        Direction expected = Direction.NORTH;
        for (int part = 0; part < 3; part++) {
            helper.assertTrue(use(helper, player, MACHINE.above(part), Direction.NORTH).consumesAction(),
                    "The furnace should rotate from part " + part);
            expected = expected.getClockWise();
            for (int i = 0; i < 3; i++) {
                var state = helper.getBlockState(MACHINE.above(i));
                helper.assertTrue(state.getValue(ThermalManaFurnaceBlock.FACING) == expected
                                && state.getValue(ThermalManaFurnaceBlock.PART).ordinal() == i
                                && state.getValue(ThermalManaFurnaceBlock.LIT),
                        "Every furnace part should retain its role and match the new facing");
            }
            var pos = helper.absolutePos(MACHINE);
            helper.assertTrue(level.getCapability(ManaCapabilities.MANA_CONTAINER, pos, expected) != null
                            && level.getCapability(ManaCapabilities.MANA_CONTAINER, pos, expected.getCounterClockWise()) == null,
                    "Mana capability should follow the new output side");
        }
        var rotated = furnace.saveWithoutMetadata(helper.getLevel().registryAccess());
        helper.assertTrue(helper.getBlockEntity(MACHINE) == furnace && furnace.getMana() == 2_000
                        && rotated.getInt("burn_time") == 80 && rotated.getInt("burn_duration") == 100
                        && furnace.getItemHandler().getStackInSlot(ThermalManaFurnaceBlockEntity.FUEL_SLOT).getCount() == 2,
                "Rotation should preserve fuel, progress and stored mana");
        helper.succeedWhen(() -> helper.assertTrue(newReceiver != null && oldReceiver != null
                        && newReceiver.getMana() > 0 && oldReceiver.getMana() == 0,
                "Mana should reach the vessel on the new side, while the previously wired vessel remains empty"));
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void wrenchCollectsFurnaceExactlyOnceFromAnyPart(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setShiftKeyDown(true);
        Item furnaceItem = BlockInit.THERMAL_MANA_FURNACE_ITEM.get();
        for (int part = 0; part < 3; part++) {
            placeFurnace(helper, player);
            helper.assertTrue(use(helper, player, MACHINE.above(part), Direction.NORTH).consumesAction(),
                    "The furnace should dismantle from part " + part);
            for (int i = 0; i < 3; i++) {
                helper.assertBlockPresent(Blocks.AIR, MACHINE.above(i));
            }
            helper.assertTrue(player.getInventory().countItem(furnaceItem) == part + 1,
                    "Each operation should collect exactly one furnace");
            helper.assertItemEntityCountIs(furnaceItem, MACHINE, 2, 0);
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void wrenchKeepsInventoryDropsAndRespectsRemovalRestrictions(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        player.setShiftKeyDown(true);
        helper.setBlock(MACHINE, BlockRegistry.MENDER.get());
        ManaDurumMenderBlockEntity mender = helper.getBlockEntity(MACHINE);
        Item mirror = ItemRegistry.SPATIAL_MIRROR.get();
        mender.setItem(0, new ItemStack(mirror));
        helper.assertTrue(mender.getItem(0).is(mirror), "The fixture must contain a supported item");
        BlockPos target = helper.absolutePos(MACHINE);

        Consumer<BlockEvent.BreakEvent> protection = event -> {
            if (event.getPlayer() == player && event.getPos().equals(target)) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, protection);
        try {
            helper.assertTrue(use(helper, player, MACHINE, Direction.NORTH) == InteractionResult.FAIL,
                    "A canceled break must reject wrench removal");
            helper.assertTrue(helper.getBlockEntity(MACHINE) == mender && mender.getItem(0).is(mirror),
                    "A rejected operation must retain the block and its contents");
        } finally {
            NeoForge.EVENT_BUS.unregister(protection);
        }

        helper.assertTrue(use(helper, player, MACHINE, Direction.NORTH).consumesAction()
                        && player.getInventory().countItem(ItemRegistry.MENDER_ITEM.get()) == 1,
                "Wrench should collect the mender directly");
        helper.assertItemEntityCountIs(mirror, MACHINE, 1, 1);
        helper.setBlock(MACHINE, BlockInit.CREATIVE_MANA_SOURCE.get());
        helper.assertTrue(use(helper, player, MACHINE, Direction.NORTH) == InteractionResult.FAIL,
                "Survival players must not dismantle creative sources");
        helper.assertBlockPresent(BlockInit.CREATIVE_MANA_SOURCE.get(), MACHINE);
        helper.setBlock(MACHINE, BlockInit.ZINC_ORE.get());
        use(helper, player, MACHINE, Direction.NORTH);
        helper.assertBlockPresent(BlockInit.ZINC_ORE.get(), MACHINE);
        helper.succeed();
    }

    @GameTest(template = "gametest/combat_geometry")
    public static void wrenchReadsEstablishedWirelessLinksWithoutRescanning(GameTestHelper helper) {
        BlockPos source = MACHINE.below();
        BlockPos relay = MACHINE.east(2);
        helper.setBlock(MACHINE.east(), Blocks.AIR);
        helper.setBlock(source, BlockInit.CREATIVE_MANA_SOURCE.get());
        helper.setBlock(MACHINE, BlockInit.MANA_NODE.get());
        helper.setBlock(relay, BlockInit.MANA_RELAY.get());

        var index = new WrenchLinkIndex();
        var expected = new WrenchLink(helper.absolutePos(MACHINE), helper.absolutePos(relay));
        helper.succeedWhen(() -> {
            index.updateFrom(helper.getLevel());
            helper.assertTrue(index.near(helper.absolutePos(MACHINE), pos -> true).equals(List.of(expected)),
                    "The overlay should read the existing wireless edge and ignore the wired link to the source");
            helper.assertTrue(index.near(helper.absolutePos(MACHINE).north(33), pos -> true).isEmpty(),
                    "Edges outside the overlay range must be excluded");
        });
    }

    @GameTest(template = "gametest/runtime")
    public static void wrenchLimitsOverlayToNearestWirelessLinks(GameTestHelper helper) {
        Set<BlockPos> waypoints = new HashSet<>();
        Set<NetworkTree.Edge> edges = new HashSet<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                BlockPos a = new BlockPos(x, 0, z);
                BlockPos b = a.above();
                waypoints.add(a);
                waypoints.add(b);
                edges.add(new NetworkTree.Edge(a, b, ConnectionMode.WIRELESS));
            }
        }
        var index = new WrenchLinkIndex();
        index.update(List.of(new NetworkSnapshot(Set.of(), waypoints, new NetworkTree(waypoints, edges))));
        var links = index.near(BlockPos.ZERO, pos -> true);
        helper.assertTrue(links.size() == 64 && links.getFirst().equals(new WrenchLink(BlockPos.ZERO, BlockPos.ZERO.above())),
                "An oversubscribed overlay should keep at most 64 links and prefer the nearest ones");
        helper.succeed();
    }

    private static ThermalManaFurnaceBlockEntity placeFurnace(GameTestHelper helper, ServerPlayer player) {
        helper.setBlock(MACHINE.above(), Blocks.AIR);
        helper.setBlock(MACHINE.above(2), Blocks.AIR);
        var block = BlockInit.THERMAL_MANA_FURNACE.get();
        var state = block.defaultBlockState().setValue(ThermalManaFurnaceBlock.LIT, true);
        helper.setBlock(MACHINE, state);
        block.setPlacedBy(helper.getLevel(), helper.absolutePos(MACHINE), state, player, ItemStack.EMPTY);
        return helper.getBlockEntity(MACHINE);
    }

    private static ServerPlayer player(GameTestHelper helper) {
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "wrench-test"));
        player.setGameMode(GameType.SURVIVAL);
        var pos = helper.absolutePos(PLAYER);
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WRENCH.get()));
        return player;
    }

    private static InteractionResult use(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face) {
        BlockPos absolute = helper.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5)),
                face, absolute, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
}
