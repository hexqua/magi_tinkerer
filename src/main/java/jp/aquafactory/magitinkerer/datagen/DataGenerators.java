package jp.aquafactory.magitinkerer.datagen;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchMagic;
import jp.aquafactory.magitinkerer.item.wrench.WrenchInteraction;
import jp.aquafactory.magitinkerer.registry.BlockRegistry;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import jp.aquafactory.magitinkerer.registry.ToolMaterialRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.ItemExistsCondition;
import net.neoforged.neoforge.common.conditions.ModLoadedCondition;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.stln.magitech.content.block.BlockInit;
import net.stln.magitech.content.item.ItemInit;
import net.stln.magitech.content.recipe.ToolMaterialRecipe;
import net.stln.magitech.feature.tool.material.ToolMaterial;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class DataGenerators {
    private DataGenerators() {
    }

    public static void gatherData(GatherDataEvent event) {
        var generator = event.getGenerator();
        var output = generator.getPackOutput();
        generator.addProvider(event.includeServer(), new MagiTinkererRecipes(output, event.getLookupProvider()));
        generator.addProvider(event.includeServer(), new MagiTinkererItemTags(output, event.getLookupProvider(),
                event.getExistingFileHelper()));
        generator.addProvider(event.includeServer(), new MachineBlockTags(output, event.getLookupProvider(),
                event.getExistingFileHelper()));
        var damageTypes = new DatapackBuiltinEntriesProvider(output, event.getLookupProvider(),
                new RegistrySetBuilder().add(Registries.DAMAGE_TYPE,
                        context -> context.register(BattleWrenchMagic.BURST, new DamageType("magitech_hollow", 0.5F))),
                Set.of(MagiTinkerer.MOD_ID));
        generator.addProvider(event.includeServer(), damageTypes);
        generator.addProvider(event.includeServer(), new TagsProvider<DamageType>(output, Registries.DAMAGE_TYPE,
                damageTypes.getRegistryProvider(), MagiTinkerer.MOD_ID, event.getExistingFileHelper()) {
            @Override
            protected void addTags(@NotNull HolderLookup.Provider lookup) {
                tag(DamageTypeTags.BYPASSES_COOLDOWN).add(BattleWrenchMagic.BURST);
                tag(Tags.DamageTypes.IS_MAGIC).add(BattleWrenchMagic.BURST);
            }
        });
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(MaterialBlockLoot::new, LootContextParamSets.BLOCK)),
                event.getLookupProvider()));
        generator.addProvider(event.includeClient(), new ToolMaterialModelProvider(output));
        generator.addProvider(event.includeClient(), new ToolMaterialSpriteSourceProvider(output, event.getLookupProvider(),
                event.getExistingFileHelper()));
        generator.addProvider(event.includeClient(), new MaterialModelProvider(output, event.getExistingFileHelper()));
        generator.addProvider(event.includeClient(), new MagiTinkererSoundDefinitions(output, event.getExistingFileHelper()));
    }

    private static final class MachineBlockTags extends BlockTagsProvider {
        private MachineBlockTags(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
                                 ExistingFileHelper existingFiles) {
            super(output, registries, MagiTinkerer.MOD_ID, existingFiles);
        }

        @Override
        protected void addTags(@NotNull HolderLookup.Provider registries) {
            tag(BlockTags.MINEABLE_WITH_AXE).add(BlockRegistry.MENDER.get());
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(BlockRegistry.MENDER.get());
            tag(WrenchInteraction.WRENCH_PICKUP).add(
                    BlockInit.ZARDIUS_CRUCIBLE.get(), BlockInit.INFUSION_ALTAR.get(),
                    BlockInit.PEDESTAL_PYLON.get(), BlockInit.MANA_NODE.get(),
                    BlockInit.MANA_RELAY.get(), BlockInit.MANA_VESSEL.get(),
                    BlockInit.MANA_STRANDER.get(), BlockInit.MANA_RECEIVER.get(),
                    BlockInit.MANA_COLLECTOR.get(), BlockInit.INFUSER.get(),
                    BlockInit.CRUSHER.get(), BlockInit.COMPRESSOR.get(),
                    BlockInit.CHILLER.get(), BlockInit.HEAT_BURNER.get(),
                    BlockInit.ENVIROMETER.get(), BlockInit.THERMAL_MANA_FURNACE.get(),
                    BlockInit.ITEM_COLLECTOR.get(), BlockInit.MANA_JUNCTION.get(),
                    BlockInit.ENTANGLER.get(), BlockInit.DETANGLER.get(),
                    BlockInit.MANA_PUMP.get(), BlockInit.ENHANCED_MANA_NODE.get(),
                    BlockInit.ENHANCED_MANA_RELAY.get(), BlockInit.ENHANCED_MANA_VESSEL.get(),
                    BlockInit.TRAP_HATCH.get(), BlockInit.CREATIVE_MANA_SOURCE.get(),
                    BlockInit.CREATIVE_MANA_SINK.get(), BlockInit.TOOL_HANGER.get(),
                    BlockInit.ENGINEERING_WORKBENCH.get(), BlockInit.ASSEMBLY_WORKBENCH.get(),
                    BlockInit.REPAIRING_WORKBENCH.get(), BlockInit.UPGRADE_WORKBENCH.get(),
                    BlockRegistry.MENDER.get());
        }
    }

    private static final class MagiTinkererRecipes extends RecipeProvider {
        private MagiTinkererRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void buildRecipes(@NotNull RecipeOutput output) {
            VanillaRecipes.buildRecipes(output);
            InfusionAltarRecipes.buildRecipes(output);
            ZardiusCrucibleRecipes.buildRecipes(output);
            buildMaterialRecipes(output);
        }

        private static void buildMaterialRecipes(RecipeOutput output) {
            materialRecipe(output, Ingredient.of(Items.PRISMARINE_CRYSTALS), ToolMaterialRegistry.PRISMARINE_CRYSTAL.get());
            materialRecipe(output, Ingredient.of(BlockRegistry.MANEUVERING_COATED_GLASS.get()),
                    ToolMaterialRegistry.MANEUVERING_COATED_GLASS.get());
            materialRecipe(output, Ingredient.of(BlockRegistry.RESTRAINT_COATED_GLASS.get()),
                    ToolMaterialRegistry.RESTRAINT_COATED_GLASS.get());
            materialRecipe(output, Ingredient.of(ItemRegistry.DURUSIUM_INGOT.get()), ToolMaterialRegistry.DURUSIUM.get());

            var malumOutput = output.withConditions(new ModLoadedCondition(MagiTinkerer.MALUM_MOD_ID),
                    new ItemExistsCondition(ToolMaterialRegistry.SOULSTAINED_STEEL_INGOT));
            materialRecipe(malumOutput, Ingredient.of(ToolMaterialRegistry.SOULSTAINED_STEEL_INGOTS),
                    ToolMaterialRegistry.SOULSTAINED_STEEL.get());
        }

        private static void materialRecipe(RecipeOutput output, Ingredient ingredient, ToolMaterial material) {
            output.accept(material.getId().withPrefix("part_material/"),
                    new ToolMaterialRecipe("", ingredient, material), null);
        }
    }

    private static final class MagiTinkererItemTags extends TagsProvider<Item> {
        private MagiTinkererItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
                                     ExistingFileHelper existingFiles) {
            super(output, Registries.ITEM, registries, MagiTinkerer.MOD_ID, existingFiles);
        }

        @Override
        protected void addTags(@NotNull HolderLookup.Provider registries) {
            tag(ToolMaterialRegistry.SOULSTAINED_STEEL_INGOTS).addOptional(ToolMaterialRegistry.SOULSTAINED_STEEL_INGOT);
            tag(Tags.Items.TOOLS_WRENCH).add(ItemRegistry.WRENCH.getKey(), ItemRegistry.BATTLE_WRENCH.getKey());
            tag(ItemTags.SWORDS).add(ItemRegistry.BATTLE_WRENCH.getKey());
            tag(ItemTags.create(ResourceLocation.fromNamespaceAndPath("curios", "belt")))
                    .add(ItemRegistry.ISOLATED_STAFF_CAST_BELT.getKey());
            tag(ItemTags.create(ResourceLocation.fromNamespaceAndPath(MagiTinkerer.FARMERS_DELIGHT_MOD_ID, "straw_harvesters")))
                    .add(ItemInit.SCYTHE.getKey());
        }
    }
}
