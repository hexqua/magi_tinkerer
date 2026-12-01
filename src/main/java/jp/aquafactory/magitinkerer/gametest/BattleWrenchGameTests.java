package jp.aquafactory.magitinkerer.gametest;

import com.mojang.authlib.GameProfile;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchMagic;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.stln.magitech.content.entity.AdjustableAttackStrengthEntity;
import net.stln.magitech.content.entity.status.AttributeInit;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolGenerator;
import net.stln.magitech.core.api.mana.ManaCapabilities;
import net.stln.magitech.data.DataAttachmentInit;
import net.stln.magitech.feature.element.Element;
import net.stln.magitech.feature.magic.spell.SpellInit;
import net.stln.magitech.feature.tool.material.MaterialInit;
import net.stln.magitech.feature.tool.property.ToolPropertyInit;
import net.stln.magitech.feature.tool.tool_type.ToolTypeInit;

import java.util.Objects;
import java.util.UUID;

@PrefixGameTestTemplate(false)
@SuppressWarnings("unused") // GameTest がアノテーションから実行する。
public final class BattleWrenchGameTests {
    private BattleWrenchGameTests() {}

    @GameTest(templateNamespace = MagiTinkerer.MOD_ID, template = "gametest/basic_floor")
    public static void directHitBurstsThroughWallAndIgnoresHitCooldown(GameTestHelper helper) {
        var player = attacker(helper);
        var primary = cow(helper, 2.5, 2.55);
        var behindWall = cow(helper, 2.5, 3.75);
        var outside = cow(helper, 0.4, 3.75);
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(2, 2, 3), Blocks.STONE);

        setMana(player, 10_000);

        player.attack(primary);
        helper.assertTrue(mana(player) == 0, "A direct hit should spend exactly the available mana");
        helper.assertTrue(wasBurst(primary), "Burst damage should follow the physical hit through its cooldown");
        helper.assertTrue(Objects.requireNonNull(primary.getLastDamageSource()).is(Tags.DamageTypes.IS_MAGIC),
                "The Hollow follow-up should be classified as magic damage");
        helper.assertTrue(wasBurst(behindWall) && outside.getHealth() == 40, "Only targets inside the burst should be hit, even through a wall");
        helper.succeed();
    }

    @GameTest(templateNamespace = MagiTinkerer.MOD_ID, template = "gametest/basic_floor")
    public static void burstAndTooltipExcludeWandModifiersAndTraits(GameTestHelper helper) {
        var player = attacker(helper);
        var primary = cow(helper, 2.5, 2.6);
        var neighbor = cow(helper, 3.6, 2.6);
        var wand = SynthesisedToolGenerator.generateTool(ToolTypeInit.WAND.get(), MaterialInit.ALCHECRYSITE.get(),
                MaterialInit.SNOW.get(), MaterialInit.IRON.get(), MaterialInit.IRON.get());
        player.setItemInHand(InteractionHand.OFF_HAND, wand);
        var wandPower = ToolPropertyInit.POWER.getId().withPrefix(ToolTypeInit.WAND.getId().getPath() + "_");
        var wandEfficiency = ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "test_wand_efficiency");
        var wandHollowPower = ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "test_wand_hollow_power");
        wand.set(DataComponents.ATTRIBUTE_MODIFIERS, wand.getAttributeModifiers()
                .withModifierAdded(AttributeInit.SPELL_POWER,
                        new AttributeModifier(wandPower, 1, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.OFFHAND)
                .withModifierAdded(AttributeInit.MANA_EFFICIENCY,
                        new AttributeModifier(wandEfficiency, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.OFFHAND)
                .withModifierAdded(AttributeInit.HOLLOW_SPELL_POWER,
                        new AttributeModifier(wandHollowPower, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                        EquipmentSlotGroup.OFFHAND));
        wand.forEachModifier(EquipmentSlot.OFFHAND, (key, modifier) ->
                Objects.requireNonNull(player.getAttribute(key)).addOrUpdateTransientModifier(modifier));

        var otherEquipment = ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "test_other_equipment");
        var potion = ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "test_potion");
        var power = Objects.requireNonNull(player.getAttribute(AttributeInit.SPELL_POWER));
        var efficiency = Objects.requireNonNull(player.getAttribute(AttributeInit.MANA_EFFICIENCY));
        power.addTransientModifier(new AttributeModifier(otherEquipment, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        efficiency.addTransientModifier(new AttributeModifier(otherEquipment, 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        Objects.requireNonNull(player.getAttribute(AttributeInit.HOLLOW_SPELL_POWER))
                .addTransientModifier(new AttributeModifier(potion, 0.5, AttributeModifier.Operation.ADD_VALUE));
        double equippedPower = power.getValue();
        double equippedEfficiency = efficiency.getValue();
        helper.assertTrue(equippedPower == 3 && equippedEfficiency == 3, "The wand must change the player's live attributes");

        var cooldowns = player.getData(DataAttachmentInit.SPELL_COOLDOWNS);
        cooldowns.update(SpellInit.NULLIXIS.get(), 100);
        var description = player.getMainHandItem().getTooltipLines(Item.TooltipContext.EMPTY, player, TooltipFlag.NORMAL)
                .stream().map(Component::getContents)
                .filter(TranslatableContents.class::isInstance).map(TranslatableContents.class::cast)
                .filter(line -> line.getKey().equals("item.magitinkerer.battle_wrench.desc_1"))
                .findFirst().orElseThrow();
        helper.assertTrue(((Component) description.getArgs()[0]).getString().equals("5 kJ")
                        && ((Component) description.getArgs()[2]).getString().equals("10"),
                "The tooltip should show the mana cost and damage after excluding the wand");
        helper.assertTrue(TextColor.fromRgb(Element.HOLLOW.getTextColor().getRGB())
                        .equals(((Component) description.getArgs()[1]).getStyle().getColor()),
                "The tooltip should use Magitech's Hollow text color for the element name");

        setMana(player, 5_000);
        player.attack(primary);
        helper.assertTrue(wasBurst(neighbor) && neighbor.getHealth() == 30 && mana(player) == 0,
                "The burst should use the other equipment and potion modifiers only");
        helper.assertTrue(cooldowns.get(SpellInit.NULLIXIS.get()).remaining() == 100 && neighbor.getTicksFrozen() == 0,
                "The burst should not apply the offhand wand's Tuning or Frozen traits");
        helper.assertTrue(power.getValue() == equippedPower && efficiency.getValue() == equippedEfficiency,
                "Calculating wrench performance should preserve the wand's live attributes");
        helper.succeed();
    }

    @GameTest(templateNamespace = MagiTinkerer.MOD_ID, template = "gametest/basic_floor")
    public static void insufficientManaAndZeroOutputDoNotBurst(GameTestHelper helper) {
        var player = attacker(helper);
        var first = cow(helper, 2.5, 2.6);
        setMana(player, 9_999);
        player.attack(first);
        helper.assertTrue(first.getHealth() < 40 && !wasBurst(first) && mana(player) == 9_999,
                "Insufficient mana should leave the physical hit and the mana balance intact");

        var second = cow(helper, 2.5, 3.6);
        Objects.requireNonNull(player.getAttribute(AttributeInit.SPELL_POWER)).setBaseValue(0);
        Objects.requireNonNull(player.getAttribute(AttributeInit.HOLLOW_SPELL_POWER)).setBaseValue(0);
        setMana(player, 10_000);
        charge(player);
        player.attack(second);
        helper.assertTrue(second.getHealth() < 40 && !wasBurst(second) && mana(player) == 10_000,
                "Non-positive spell output should not deal burst damage or spend mana");
        helper.succeed();
    }

    @GameTest(templateNamespace = MagiTinkerer.MOD_ID, template = "gametest/basic_floor")
    public static void shieldContactFiresAndShieldStillBlocksDamage(GameTestHelper helper) {
        var player = attacker(helper);
        setMana(player, 10_000);
        var defender = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(2.5, 1, 3.25));
        defender.setYRot(180);
        defender.setYHeadRot(180);
        defender.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        defender.startUsingItem(InteractionHand.OFF_HAND);
        var neighbor = cow(helper, 3.6, 3.25);

        helper.runAfterDelay(6, () -> {
            helper.assertTrue(defender.isBlocking(), "The shield fixture should be active");
            defender.setYRot(180);
            defender.setYHeadRot(180);
            float health = defender.getHealth();
            player.attack(defender);
            helper.assertTrue(mana(player) == 0 && wasBurst(neighbor), "A fully blocked direct hit should still fire one burst");
            helper.assertTrue(defender.getHealth() == health, "Both hits should respect the shield");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = MagiTinkerer.MOD_ID, template = "gametest/basic_floor")
    public static void lethalHitStillSpendsManaWithoutSurvivors(GameTestHelper helper) {
        var player = attacker(helper);
        var victim = cow(helper, 2.5, 2.55);
        victim.setHealth(1);
        setMana(player, 10_000);
        player.attack(victim);
        helper.assertTrue(victim.isDeadOrDying() && mana(player) == 0,
                "A lethal physical hit should consume mana even with no surviving targets");
        helper.succeed();
    }

    static void verifyVanillaSweep(GameTestHelper helper) {
        var player = attacker(helper);
        player.setOnGround(true);
        var direct = cow(helper, 2.5, 2.6);
        var swept = cow(helper, 3.5, 2.6);
        setMana(player, 20_000);
        player.attack(direct);
        helper.assertTrue(wasBurst(direct) && swept.getHealth() < 35 && mana(player) == 10_000,
                "A swing with a regular sweep hit should still generate just the direct target's burst");
        helper.succeed();
    }

    public static FakePlayer attacker(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 4, 4, 4)) {
            helper.setBlock(pos, Blocks.AIR);
        }
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "battle-wrench-test"));
        var weapon = new ItemStack(ItemRegistry.BATTLE_WRENCH.get());
        player.setPos(helper.absoluteVec(new Vec3(2.5, 1, 1)));
        player.setYRot(0);
        player.setXRot(25);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        player.doTick();
        for (var entry : weapon.getAttributeModifiers().modifiers()) {
            Objects.requireNonNull(player.getAttribute(entry.attribute())).addOrUpdateTransientModifier(entry.modifier());
        }
        player.setOnGround(false);
        charge(player);
        return player;
    }

    public static LivingEntity cow(GameTestHelper helper, double x, double z) {
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(x, 1, z));
        target.setNoGravity(true);
        Objects.requireNonNull(target.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(40);
        target.setHealth(40);
        return target;
    }

    public static boolean wasBurst(LivingEntity entity) {
        return entity.getLastDamageSource() != null && entity.getLastDamageSource().is(BattleWrenchMagic.BURST);
    }

    public static void setMana(FakePlayer player, long amount) {
        Objects.requireNonNull(player.getCapability(ManaCapabilities.MANA_CAPABLE_ENTITY)).setMana(amount);
    }

    public static long mana(FakePlayer player) {
        return Objects.requireNonNull(player.getCapability(ManaCapabilities.MANA_CAPABLE_ENTITY)).getMana();
    }

    private static void charge(FakePlayer player) {
        ((AdjustableAttackStrengthEntity) player).setLastAttackedTicks(40);
    }
}
