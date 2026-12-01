package jp.aquafactory.magitinkerer.item.wrench;

import jp.aquafactory.magitinkerer.block.mender.MenderDisplayScale;
import jp.aquafactory.magitinkerer.client.item.wrench.BattleWrenchRenderer;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.stln.magitech.content.item.ItemInit;
import net.stln.magitech.feature.element.Element;
import net.stln.magitech.feature.tool.property.ToolProperties;
import net.stln.magitech.feature.tool.property.ToolPropertyCategory;
import net.stln.magitech.feature.tool.tool_category.ToolCategoryInit;
import net.stln.magitech.feature.tool.trait.TraitInit;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;

import static jp.aquafactory.magitinkerer.MagiTinkerer.MOD_ID;

public final class BattleWrenchItem extends SwordItem implements GeoItem, MenderDisplayScale {
    private static final int ENDER_DRAW_LEVEL = 2;
    private static final int DESCRIPTION_COLOR = 0xC0C0C0;
    private static final String DESCRIPTION = "item.magitinkerer.battle_wrench.desc_";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final Tier WRENCH_TIER = new Tier() {
        @Override
        public int getUses() {
            return 1009;
        }

        @Override
        public float getSpeed() {
            return 1;
        }

        @Override
        public float getAttackDamageBonus() {
            return 0;
        }

        @Override
        public @NotNull TagKey<Block> getIncorrectBlocksForDrops() {
            return BlockTags.INCORRECT_FOR_IRON_TOOL;
        }

        @Override
        public int getEnchantmentValue() {
            return 22;
        }

        @Override
        public @NotNull Ingredient getRepairIngredient() {
            return Ingredient.of(ItemInit.FLUXIUM_INGOT.get());
        }
    };

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public BattleWrenchItem(Properties properties) {
        super(WRENCH_TIER, properties.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_ID, 5,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_ID, -2.4,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.BLOCK_INTERACTION_RANGE, new AttributeModifier(
                        ResourceLocation.fromNamespaceAndPath(MOD_ID, "battle_wrench_block_reach"), 2,
                        AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    @Override
    public @NotNull InteractionResult onItemUseFirst(@NotNull ItemStack stack, @NotNull UseOnContext context) {
        return WrenchInteraction.use(stack, context);
    }

    @Override
    public boolean canAttackBlock(@NotNull BlockState state, @NotNull Level level, @NotNull BlockPos pos,
                                  @NotNull Player player) {
        return super.canAttackBlock(state, level, pos, player) || WrenchRemoval.isRemovalPart(player, level, pos, state);
    }

    @Override
    public boolean mineBlock(@NotNull ItemStack stack, @NotNull Level level, @NotNull BlockState state,
                             @NotNull BlockPos pos, @NotNull LivingEntity miner) {
        return WrenchRemoval.isRemoving(miner, level, pos, state) || super.mineBlock(stack, level, state, pos, miner);
    }

    @Override
    public void inventoryTick(@NotNull ItemStack stack, @NotNull Level level, @NotNull Entity entity,
                              int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (entity instanceof Player player && player.isCrouching()
                && (player.getMainHandItem() == stack || player.getOffhandItem() == stack)) {
            TraitInit.ENDER_DRAW.get().handTick(player, level, stack, ENDER_DRAW_LEVEL,
                    new ToolProperties(ToolCategoryInit.ALL), true);
        }
    }

    public static void addTooltip(ItemTooltipEvent event) {
        if (!event.getItemStack().is(ItemRegistry.BATTLE_WRENCH.get())) {
            return;
        }
        var performance = BattleWrenchMagic.performance(event.getEntity());
        String cost = Double.isFinite(performance.costKj()) ? (long) performance.costKj() + " kJ" : "∞ kJ";
        String damage = ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(Math.max(0, performance.damage()));
        int manaColor = Element.MANA.getTextColor().getRGB();
        var enderDraw = TraitInit.ENDER_DRAW.get();
        event.getToolTip().addAll(1, List.of(
                Component.translatable(DESCRIPTION + "1",
                        Component.literal(cost).withColor(manaColor),
                        Element.HOLLOW.getDisplayName().withColor(Element.HOLLOW.getTextColor().getRGB()),
                        Component.literal(damage).withColor(ToolPropertyCategory.ATTACK.getColor().getRGB()))
                        .withColor(DESCRIPTION_COLOR),
                Component.translatable(DESCRIPTION + "2").withColor(DESCRIPTION_COLOR),
                Component.translatable(DESCRIPTION + "3").withColor(DESCRIPTION_COLOR),
                Component.translatable(DESCRIPTION + "4",
                        enderDraw.getComponent().append(Component.literal(" [02]").withColor(enderDraw.getColor().getRGB())),
                        Component.translatable("block.magitinkerer.mana_durum_mender").withColor(manaColor))
                        .withColor(DESCRIPTION_COLOR),
                Component.translatable("tooltip.item.magitinkerer.battle_wrench").withColor(0x808080)));
    }

    @Override
    public float getMenderDisplayScale() {
        return 0.375F;
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        BattleWrenchRenderer.create(consumer);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "idle", state -> state.setAndContinue(IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
