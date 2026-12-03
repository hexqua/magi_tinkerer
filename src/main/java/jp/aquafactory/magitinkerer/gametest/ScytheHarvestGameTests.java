package jp.aquafactory.magitinkerer.gametest;

import com.mojang.authlib.GameProfile;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolGenerator;
import net.stln.magitech.feature.tool.material.MaterialInit;
import net.stln.magitech.feature.tool.tool_type.ToolTypeInit;

import java.util.List;
import java.util.UUID;

@EventBusSubscriber(modid = MagiTinkerer.MOD_ID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused") // GameTest がアノテーションから実行する。
public final class ScytheHarvestGameTests {
    private static final BlockPos TARGET = new BlockPos(1, 2, 2);
    private static final BlockPos ADJACENT = TARGET.east();

    @SubscribeEvent
    public static void register(RegisterGameTestsEvent event) {
        if (ModList.get().isLoaded(MagiTinkerer.FARMERS_DELIGHT_MOD_ID)) {
            event.register(ScytheHarvestGameTests.class);
        }
    }

    @GameTest(templateNamespace = MagiTinkerer.MOD_ID, template = "gametest/basic_floor")
    public static void scytheHarvestsStrawFromBothRicePlants(GameTestHelper helper) {
        var rice = BuiltInRegistries.BLOCK.getOptional(farmersDelight("rice")).orElseThrow();
        var panicles = BuiltInRegistries.BLOCK.getOptional(farmersDelight("rice_panicles")).orElseThrow();
        var straw = BuiltInRegistries.ITEM.getOptional(farmersDelight("straw")).orElseThrow();
        var harvestedPanicle = BuiltInRegistries.ITEM.getOptional(farmersDelight("rice_panicle")).orElseThrow();
        var positions = List.of(TARGET, ADJACENT);
        for (BlockPos pos : positions) {
            helper.setBlock(pos.below(2), Blocks.DIRT);
            helper.setBlock(pos.below(), rice.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3));
        }
        for (BlockPos pos : positions) {
            helper.setBlock(pos, panicles.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3));
            helper.assertBlockPresent(panicles, pos);
        }

        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "scythe-harvest"));
        player.setGameMode(GameType.SURVIVAL);
        var playerPos = helper.absolutePos(TARGET.north().below());
        player.setPos(playerPos.getX() + 0.5, playerPos.getY(), playerPos.getZ() + 0.5);
        var scythe = SynthesisedToolGenerator.generateTool(ToolTypeInit.SCYTHE.get(), MaterialInit.IRON.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, scythe);

        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(TARGET)), "The scythe should break the targeted panicle");
        for (BlockPos pos : positions) {
            helper.assertBlockPresent(Blocks.AIR, pos);
            helper.assertBlockPresent(rice, pos.below());
            helper.assertItemEntityCountIs(straw, pos, 0, 1);
            helper.assertItemEntityCountIs(harvestedPanicle, pos, 0, 1);
        }
        helper.succeed();
    }

    private static ResourceLocation farmersDelight(String path) {
        return ResourceLocation.fromNamespaceAndPath(MagiTinkerer.FARMERS_DELIGHT_MOD_ID, path);
    }
}
