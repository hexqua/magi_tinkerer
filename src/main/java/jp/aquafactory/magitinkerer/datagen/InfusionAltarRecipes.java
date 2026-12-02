package jp.aquafactory.magitinkerer.datagen;

import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.stln.magitech.content.block.BlockInit;
import net.stln.magitech.content.item.ItemInit;
import net.stln.magitech.content.recipe.InfusionRecipe;

import java.util.List;

final class InfusionAltarRecipes {
    private InfusionAltarRecipes() {
    }

    static void buildRecipes(RecipeOutput output) {
        output.accept(
                ItemRegistry.SIGNUM_THREAD.getId().withPrefix("infusion/"),
                new InfusionRecipe(
                        "",
                        SizedIngredient.of(Items.STRING, 4),
                        List.of(
                                SizedIngredient.of(ItemInit.PHANTOM_CRYSTAL.get(), 2),
                                SizedIngredient.of(ItemInit.HIGH_PURITY_FLUORITE.get(), 2)
                        ),
                        40_000,
                        ItemRegistry.SIGNUM_THREAD.toStack(1)
                ),
                null
        );

        output.accept(
                ItemRegistry.SPATIAL_MIRROR.getId().withPrefix("infusion/"),
                new InfusionRecipe(
                        "",
                        SizedIngredient.of(Items.STICK, 1),
                        List.of(
                                SizedIngredient.of(ItemRegistry.DURUSIUM_INGOT.get(), 4),
                                SizedIngredient.of(ItemInit.HOLLOW_CRYSTAL.get(), 8),
                                SizedIngredient.of(ItemInit.HIGH_PURITY_FLUORITE.get(), 2),
                                SizedIngredient.of(BlockInit.MANA_INSULATING_GLASS.get(), 1)
                        ),
                        40_000,
                        ItemRegistry.SPATIAL_MIRROR.toStack(1)
                ),
                null
        );

        output.accept(
                ItemRegistry.DIMENSIONAL_MIRROR.getId().withPrefix("infusion/"),
                new InfusionRecipe(
                        "",
                        SizedIngredient.of(ItemRegistry.SPATIAL_MIRROR.get(), 1),
                        List.of(
                                SizedIngredient.of(Blocks.LODESTONE, 1),
                                SizedIngredient.of(ItemInit.HOLLOW_CRYSTAL.get(), 8)
                        ),
                        500_000,
                        ItemRegistry.DIMENSIONAL_MIRROR.toStack(1)
                ),
                null
        );

        output.accept(
                ItemRegistry.BATTLE_WRENCH.getId().withPrefix("infusion/"),
                new InfusionRecipe(
                        "",
                        SizedIngredient.of(ItemRegistry.WRENCH.get(), 1),
                        List.of(
                                SizedIngredient.of(ItemInit.FLUXIUM_INGOT.get(), 4),
                                SizedIngredient.of(ItemRegistry.DURUSIUM_INGOT.get(), 2),
                                SizedIngredient.of(ItemInit.ENDER_METAL_INGOT.get(), 4),
                                SizedIngredient.of(ItemInit.HOLLOW_CRYSTAL.get(), 4),
                                SizedIngredient.of(ItemInit.TREMOR_CRYSTAL.get(), 8)
                        ),
                        500_000,
                        ItemRegistry.BATTLE_WRENCH.toStack(1)
                ),
                null
        );

        output.accept(
                ItemRegistry.ISOLATED_STAFF_CAST_BELT.getId().withPrefix("infusion/"),
                new InfusionRecipe(
                        "",
                        SizedIngredient.of(ItemInit.FLUXIUM_INGOT.get(), 4),
                        List.of(
                                SizedIngredient.of(Items.LEATHER, 4),
                                SizedIngredient.of(ItemInit.HIGH_PURITY_FLUORITE.get(), 8),
                                SizedIngredient.of(ItemInit.MAGIC_CRYSTAL.get(), 8),
                                SizedIngredient.of(ItemInit.TREMOR_CRYSTAL.get(), 4)
                        ),
                        500_000,
                        ItemRegistry.ISOLATED_STAFF_CAST_BELT.toStack(1)
                ),
                null
        );
    }
}
