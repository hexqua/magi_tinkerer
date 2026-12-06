package jp.aquafactory.magitinkerer.gametest;

import com.mojang.authlib.GameProfile;
import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltHeldCast;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltItem;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltTraits;
import jp.aquafactory.magitinkerer.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.stln.magitech.content.entity.magicentity.ignisca.IgniscaEntity;
import net.stln.magitech.content.entity.status.AttributeInit;
import net.stln.magitech.content.item.ItemInit;
import net.stln.magitech.content.item.component.ComponentInit;
import net.stln.magitech.content.item.component.SpellComponent;
import net.stln.magitech.content.item.tool.toolitem.SynthesisedToolGenerator;
import net.stln.magitech.content.item.tool.toolitem.WandItem;
import net.stln.magitech.content.sound.SoundInit;
import net.stln.magitech.data.DataAttachmentInit;
import net.stln.magitech.feature.magic.MagicPerformanceHelper;
import net.stln.magitech.feature.magic.charge.ChargeData;
import net.stln.magitech.feature.magic.charge.EntityChargeTickEvent;
import net.stln.magitech.feature.magic.spell.ISpell;
import net.stln.magitech.feature.magic.spell.SpellInit;
import net.stln.magitech.feature.magic.spell.property.SpellPropertyInit;
import net.stln.magitech.feature.tool.material.MaterialInit;
import net.stln.magitech.feature.tool.material.ToolMaterial;
import net.stln.magitech.feature.tool.tool_type.ToolTypeInit;
import net.stln.magitech.helper.ComponentHelper;
import org.jetbrains.annotations.NotNull;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(MagiTinkerer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StaffBeltGameTests {
    private StaffBeltGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void storedEnderDrawWorksWithABrokenWand(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        player.setOldPosAndRot();
        var wand = initializedWand(player, makeWand(MaterialInit.ENDER_METAL.get()));
        wand.setDamageValue(wand.getMaxDamage() - 1);
        wand.set(ComponentInit.BROKEN_COMPONENT, true);
        var belt = equipBelt(player, wand);
        Vec3 start = player.position().add(0, 0.5, 2);
        var item = new ItemEntity(player.level(), start.x, start.y, start.z, new ItemStack(Items.STICK));
        helper.assertTrue(player.level().addFreshEntity(item), "The Ender Draw target must spawn");
        var tick = new PlayerTickEvent.Post(player);

        StaffBeltTraits.onPlayerTick(tick);
        helper.assertTrue(item.position().equals(start), "Ender Draw must wait until the player crouches");
        player.setPose(Pose.CROUCHING);
        StaffBeltTraits.onPlayerTick(tick);
        helper.assertTrue(item.position().equals(player.position()) && item.getDeltaMovement().equals(Vec3.ZERO),
                "The broken stored wand must draw in the item while crouching");
        helper.assertTrue(ItemStack.matches(wand, StaffBeltItem.storedStaff(belt)),
                "Ender Draw must preserve the stored wand");
        item.discard();
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor", timeoutTicks = 320)
    public static void storedGrowthRepairsOutsideACharge(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var wand = initializedWand(player, makeWand(MaterialInit.MOSS.get()));
        wand.setDamageValue(5);
        var belt = equipBelt(player, wand);
        equipSpell(player, SpellInit.FULGENZA.get());
        chargeMana(player);
        var level = player.serverLevel();
        helper.assertTrue(level.canSeeSky(player.blockPosition()), "The Growth fixture must have open sky");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.getGameTime() % 300 == 0,
                        "Waiting for the level-one Growth repair tick"))
                .thenExecute(() -> {
                    var tick = new PlayerTickEvent.Post(player);
                    helper.assertTrue(StaffBeltCast.tryCast(player), "The stored wand must begin charging");
                    var stored = belt.get(ItemRegistry.STORED_STAFF);
                    StaffBeltTraits.onPlayerTick(tick);
                    tickCharge(player);
                    helper.assertTrue(belt.get(ItemRegistry.STORED_STAFF) == stored
                                    && StaffBeltHeldCast.ownsCharge(player),
                            "Growth must leave the stored wand and its charge active");
                    StaffBeltHeldCast.cancel(player);

                    var damaged = StaffBeltItem.storedStaff(belt);
                    damaged.setDamageValue(damaged.getMaxDamage() - 1);
                    damaged.set(ComponentInit.BROKEN_COMPONENT, true);
                    belt.set(ItemRegistry.STORED_STAFF, ItemContainerContents.fromItems(List.of(damaged)));
                    StaffBeltTraits.onPlayerTick(tick);
                    var repaired = StaffBeltItem.storedStaff(belt);
                    helper.assertTrue(repaired.getDamageValue() == damaged.getDamageValue() - 1
                                    && !ComponentHelper.isBroken(repaired),
                            "Growth must repair the stored wand and clear its broken flag");
                })
                .thenSucceed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void storesOneStaffAndPreservesItsComponents(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var item = ItemRegistry.ISOLATED_STAFF_CAST_BELT.get();
        var belt = new ItemStack(item);
        var staff = initializedWand(player);
        staff.setDamageValue(3);
        ComponentHelper.updateProgression(staff, 0, previous -> previous + 2);
        ItemStack expected = staff.copy();
        var inventory = new SimpleContainer(staff, belt);
        var staffSlot = new Slot(inventory, 0, 0, 0);
        var beltSlot = new Slot(inventory, 1, 0, 0);

        helper.assertTrue(item.overrideStackedOnOther(belt, staffSlot, ClickAction.SECONDARY, player)
                && staffSlot.getItem().isEmpty(), "The cursor belt should take one wand from the slot");
        var extra = new ItemStack(ItemInit.STAFF.get());
        item.overrideOtherStackedOnMe(belt, extra, beltSlot, ClickAction.SECONDARY, player, SlotAccess.NULL);
        helper.assertTrue(extra.getCount() == 1 && ItemStack.matches(expected, StaffBeltItem.storedStaff(belt)),
                "A second staff should leave both items untouched");

        var registries = helper.getLevel().registryAccess();
        ItemStack loaded = ItemStack.parse(registries, belt.save(registries)).orElseThrow();
        item.overrideOtherStackedOnMe(loaded, ItemStack.EMPTY, beltSlot, ClickAction.SECONDARY, player, SlotAccess.NULL);
        helper.assertTrue(ItemStack.matches(expected, StaffBeltItem.storedStaff(loaded)),
                "A failed extraction should preserve the saved wand and all its components");
        item.overrideOtherStackedOnMe(loaded, ItemStack.EMPTY, beltSlot, ClickAction.SECONDARY, player,
                SlotAccess.forContainer(inventory, 0));
        helper.assertTrue(ItemStack.matches(expected, staffSlot.getItem()) && StaffBeltItem.storedStaff(loaded).isEmpty(),
                "The stored wand should be recovered intact");

        var stone = new ItemStack(Items.STONE);
        item.overrideOtherStackedOnMe(loaded, stone, beltSlot, ClickAction.SECONDARY, player, SlotAccess.NULL);
        helper.assertTrue(stone.getCount() == 1 && StaffBeltItem.storedStaff(loaded).isEmpty(),
                "A non-staff item should stay on the cursor");
        item.overrideOtherStackedOnMe(loaded, extra, beltSlot, ClickAction.SECONDARY, player, SlotAccess.NULL);
        helper.assertTrue(extra.isEmpty() && StaffBeltItem.storedStaff(loaded).is(ItemInit.STAFF.get()),
                "A greatstaff on the cursor should fit an empty belt");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void storedCastUsesStaffPerformanceAndLeavesWrenchUntouched(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var spell = SpellInit.IGNISCA.get();
        var wand = initializedWand(player);
        var wrench = player.getMainHandItem();
        var originalTooltip = wrenchTooltip(player, wrench);
        player.setItemInHand(InteractionHand.OFF_HAND, wand);
        long cost = (long) (MagicPerformanceHelper.getEffectiveCost(player, wand, spell) * 1000L);
        int cooldown = MagicPerformanceHelper.getEffectiveCooldown(player, wand, spell);
        float damage = MagicPerformanceHelper.getOutgoingMagicDamage(player, wand, SpellPropertyInit.DAMAGE, spell);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        var freshWand = makeWand();
        helper.assertTrue(freshWand.getMaxDamage() == 0, "The assembly fixture should be uninitialized");
        var belt = equipBelt(player, freshWand);
        var beltSlots = CuriosApi.getCuriosInventory(player).orElseThrow().getStacksHandler("belt").orElseThrow();
        if (beltSlots.getSlots() < 2) {
            beltSlots.grow(1);
        }
        beltSlots.getStacks().setStackInSlot(0, ItemInit.TOOL_BELT.toStack());
        beltSlots.getStacks().setStackInSlot(1, belt);
        equipSpell(player, spell);
        double initialPower = player.getAttributeValue(AttributeInit.SPELL_POWER);
        long initialMana = 100_000;
        BattleWrenchGameTests.setMana(player, initialMana);

        helper.assertTrue(StaffBeltCast.findUsableStoredStaff(player).is(ItemInit.WAND.get()),
                "The stored wand should be available to the HUD with a tool belt equipped");
        helper.assertTrue(StaffBeltCast.tryCast(player),
                "The staff belt should cast the selected instant spell with a tool belt equipped");
        var shots = helper.getLevel().getEntitiesOfClass(IgniscaEntity.class, player.getBoundingBox().inflate(2),
                projectile -> projectile.getOwner() == player);
        helper.assertTrue(shots.size() == 1 && Math.abs(shots.getFirst().getDamage() - damage) < 0.001,
                "One projectile with the normal wand's damage should be created");
        helper.assertTrue(BattleWrenchGameTests.mana(player) == initialMana - cost
                        && player.getData(DataAttachmentInit.SPELL_COOLDOWNS).get(spell).length() == cooldown,
                "Mana consumption and cooldown should match the held wand");
        var used = StaffBeltItem.storedStaff(belt);
        helper.assertTrue(used.getMaxDamage() == wand.getMaxDamage() && used.getDamageValue() == wand.getDamageValue() + 1
                        && ComponentHelper.getProgression(used) == ComponentHelper.getProgression(wand) + 1,
                "The belt should retain the wand's new damage and progression");
        helper.assertTrue(player.getMainHandItem() == wrench && player.getOffhandItem().isEmpty()
                        && player.getAttributeValue(AttributeInit.SPELL_POWER) == initialPower
                        && wrenchTooltip(player, wrench).equals(originalTooltip),
                "The cast should leave the hands, live attributes and wrench performance intact");
        assertRejected(helper, player, belt, "cooldown");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void checksCastConditionsAndPrefersHeldWands(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var belt = equipBelt(player, makeWand());
        var wand = initializedWand(player);
        var spell = SpellInit.IGNISCA.get();
        equipSpell(player, spell);
        assertRejected(helper, player, belt, "insufficient mana");
        BattleWrenchGameTests.setMana(player, 100_000);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        helper.assertTrue(player.isUsingItem(), "The shield fixture should be in use");
        assertRejected(helper, player, belt, "item in use");
        player.stopUsingItem();

        player.setItemInHand(InteractionHand.OFF_HAND, wand);
        wand.set(ComponentInit.BROKEN_COMPONENT, true);
        assertRejected(helper, player, belt, "broken held wand");
        helper.assertTrue(wand.getDamageValue() == 0, "The broken held wand should retain its damage");
        wand.set(ComponentInit.BROKEN_COMPONENT, false);
        helper.assertTrue(StaffBeltCast.tryCast(player) && wand.getDamageValue() == 1
                        && StaffBeltItem.storedStaff(belt).getDamageValue() == 0,
                "The offhand wand should take priority over the belt");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void warnsWhenStoredWandBreaksAndRejectsBrokenWands(GameTestHelper helper) {
        List<Component> actionBar = new ArrayList<>();
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "staff-belt-break")) {
            @Override
            public void displayClientMessage(@NotNull Component message, boolean overlay) {
                if (overlay) {
                    actionBar.add(message);
                }
            }
        };
        player.setPos(helper.absoluteVec(new Vec3(2.5, 1, 1)));
        player.setXRot(90);
        var wand = initializedWand(player);
        wand.setDamageValue(wand.getMaxDamage() - 2);
        var belt = equipBelt(player, wand);
        equipSpell(player, SpellInit.FULGENZA.get());
        chargeMana(player);

        helper.assertTrue(StaffBeltCast.tryCast(player), "The last point of durability should still allow one charge");
        advanceToRelease(player);
        tickCharge(player);
        var broken = StaffBeltItem.storedStaff(belt);
        helper.assertTrue(ComponentHelper.isBroken(broken) && broken.getDamageValue() == broken.getMaxDamage() - 1,
                "The last cast should leave the wand at zero durability");
        var name = wand.getHoverName();
        String prefix = "message.magitinkerer.isolated_staff_cast_belt.";
        var warning = Component.translatable(prefix + "broken", name).withStyle(ChatFormatting.YELLOW);
        helper.assertTrue(actionBar.equals(List.of(warning)),
                "Breaking the stored wand should display one yellow warning naming the wand");

        assertRejected(helper, player, belt, "broken stored wand");
        var beltError = Component.translatable(prefix + "cant_cast_by_broken", name).withColor(0xFF8080);
        helper.assertTrue(actionBar.equals(List.of(warning, beltError)), "The next cast should display the belt error");

        player.setItemInHand(InteractionHand.MAIN_HAND, broken);
        assertRejected(helper, player, belt, "broken held wand");
        var handError = Component.translatable(prefix + "cant_cast_by_broken_hand", name).withColor(0xFF8080);
        helper.assertTrue(actionBar.equals(List.of(warning, beltError, handError)),
                "A broken held wand should display the hand error");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void chargeUsesTheStartedWandAndReleasesOnce(GameTestHelper helper) {
        verifyReleasedCharge(helper, false);
        verifyReleasedCharge(helper, true);
        helper.succeed();
    }

    private static void verifyReleasedCharge(GameTestHelper helper, boolean held) {
        var player = BattleWrenchGameTests.attacker(helper);
        var spell = SpellInit.FULGENZA.get();
        var wand = initializedWand(player);
        var belt = equipBelt(player, held ? ItemStack.EMPTY : wand);
        equipSpell(player, spell);
        chargeMana(player);
        long mana = BattleWrenchGameTests.mana(player);
        player.setXRot(12);
        var target = BattleWrenchGameTests.cow(helper, 2.5, 3.25);
        Objects.requireNonNull(target.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(200);
        target.setHealth(200);
        player.setItemInHand(InteractionHand.OFF_HAND, wand);
        int duration = (int) MagicPerformanceHelper.getEffectiveChargeTime(player, wand, spell);
        int cooldown = MagicPerformanceHelper.getEffectiveCooldown(player, wand, spell);
        long cost = (long) (MagicPerformanceHelper.getEffectiveCost(player, wand, spell) * 1000L);
        float damage = MagicPerformanceHelper.getEffectiveMagicDamage(player, wand, spell, target);
        if (!held) {
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }
        int progression = ComponentHelper.getProgression(wand);

        helper.assertTrue(StaffBeltCast.tryCast(player) && !player.isUsingItem(),
                "A charge should begin without starting vanilla item use");
        var charge = player.getData(DataAttachmentInit.SPELL_CHARGE);
        helper.assertTrue(charge.charge().length() == duration && !StaffBeltCast.tryCast(player),
                "The resolved wand should determine the duration and repeated presses should be rejected");
        EntityChargeTickEvent.chargeTick(new EntityTickEvent.Pre(player));
        helper.assertTrue(player.getData(DataAttachmentInit.SPELL_CHARGE) == charge,
                "Magitech's ticker should leave the belt charge to its owner");
        advanceToRelease(player);
        helper.assertTrue(BattleWrenchGameTests.mana(player) == mana && target.getHealth() == 200
                        && (held ? wand : StaffBeltItem.storedStaff(belt)).getDamageValue() == 0,
                "Charging should not spend mana, damage a target or use durability");
        tickCharge(player);
        tickCharge(player);
        StaffBeltHeldCast.cancel(player);

        var used = held ? wand : StaffBeltItem.storedStaff(belt);
        helper.assertTrue(used.getDamageValue() == 1 && ComponentHelper.getProgression(used) == progression + 1,
                "Release should update the originating wand exactly once");
        helper.assertTrue(BattleWrenchGameTests.mana(player) == mana - cost
                        && player.getData(DataAttachmentInit.SPELL_COOLDOWNS).get(spell).length() == cooldown,
                "Release should apply the wand's effective mana cost and cooldown");
        helper.assertTrue(Math.abs(target.getHealth() - (200 - damage)) < 0.001,
                "The beam should deal the originating wand's effective damage");
        target.discard();
        helper.assertTrue(player.getData(DataAttachmentInit.SPELL_CHARGE).spell().isEmpty(),
                "Completed charges should clear the gauge");
    }

    @GameTest(template = "gametest/basic_floor")
    public static void cancelsChargeWithoutSpendingResources(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var spell = SpellInit.FULGENZA.get();
        var original = initializedWand(player);
        var belt = equipBelt(player, original);
        var threadbound = equipSpell(player, spell);
        chargeMana(player);

        helper.assertTrue(StaffBeltCast.tryCast(player), "The release-cancellation fixture should start");
        advanceToRelease(player);
        StaffBeltHeldCast.cancel(player);
        assertChargeCancelled(helper, player, belt, original, 700_000, "key release");

        helper.assertTrue(StaffBeltCast.tryCast(player), "A new charge should start after cancellation");
        var replacement = original.copy();
        replacement.setDamageValue(5);
        belt.set(ItemRegistry.STORED_STAFF, ItemContainerContents.fromItems(List.of(replacement)));
        tickCharge(player);
        assertChargeCancelled(helper, player, belt, replacement, 700_000, "stored wand changed");

        helper.assertTrue(StaffBeltCast.tryCast(player), "The spell-selection fixture should start");
        threadbound.set(ComponentInit.SPELL_COMPONENT, new SpellComponent(List.of(SpellInit.IGNISCA.get()), 0));
        tickCharge(player);
        assertChargeCancelled(helper, player, belt, replacement, 700_000, "spell changed");
        threadbound.set(ComponentInit.SPELL_COMPONENT, new SpellComponent(List.of(spell), 0));

        helper.assertTrue(StaffBeltCast.tryCast(player), "The item-use fixture should start");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(InteractionHand.OFF_HAND);
        tickCharge(player);
        assertChargeCancelled(helper, player, belt, replacement, 700_000, "another item in use");
        helper.assertTrue(player.isUsingItem(), "Cancelling a belt charge should leave the other item in use");
        player.stopUsingItem();

        helper.assertTrue(StaffBeltCast.tryCast(player), "The low-mana fixture should start with enough mana");
        advanceToRelease(player);
        BattleWrenchGameTests.setMana(player, 0);
        tickCharge(player);
        assertChargeCancelled(helper, player, belt, replacement, 0, "not enough mana at release");

        chargeMana(player);
        player.setItemInHand(InteractionHand.OFF_HAND, original);
        helper.assertTrue(StaffBeltCast.tryCast(player), "The held-wand replacement fixture should start");
        player.setItemInHand(InteractionHand.OFF_HAND, replacement.copy());
        tickCharge(player);
        assertChargeCancelled(helper, player, belt, replacement, 700_000, "held wand changed");
        helper.assertTrue(original.getDamageValue() == 0, "The displaced wand should retain its durability");

        helper.assertTrue(StaffBeltCast.tryCast(player), "The charge ownership fixture should start");
        var other = ChargeData.of(spell, 15);
        player.setData(DataAttachmentInit.SPELL_CHARGE, other);
        tickCharge(player);
        helper.assertTrue(player.getData(DataAttachmentInit.SPELL_CHARGE) == other,
                "Cancelling a belt charge should preserve a replacement charge");
        EntityChargeTickEvent.chargeTick(new EntityTickEvent.Pre(player));
        helper.assertTrue(player.getData(DataAttachmentInit.SPELL_CHARGE).charge().remaining() == 14,
                "Magitech's ticker should still advance charges it owns");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void playsFulgenzaChargeSoundDuringTheCharge(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var wand = initializedWand(player);
        var spell = SpellInit.FULGENZA.get();
        equipBelt(player, wand);
        equipSpell(player, spell);
        chargeMana(player);
        var speed = Objects.requireNonNull(player.getAttribute(AttributeInit.CHARGE_SPEED));
        speed.setBaseValue(2);
        player.setItemInHand(InteractionHand.OFF_HAND, wand);
        float fastSpeed = MagicPerformanceHelper.getEffectiveSpellProperty(player, wand, 0, 1, AttributeInit.CHARGE_SPEED);
        var pitches = new ArrayList<Float>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() == player.level() && event.getPosition().equals(player.position())
                    && event.getSound() != null && event.getSound().value() == SoundInit.FULGENZA_CHARGE.get()) {
                pitches.add(event.getOriginalPitch());
            }
        };

        NeoForge.EVENT_BUS.addListener(listener);
        try {
            helper.assertTrue(StaffBeltCast.tryCast(player) && pitches.equals(List.of(fastSpeed)),
                    "A fast held wand should play the charge sound at the start using its charge speed as pitch");
            StaffBeltHeldCast.cancel(player);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            pitches.clear();
            helper.assertTrue(StaffBeltCast.tryCast(player) && pitches.equals(List.of(fastSpeed)),
                    "A fast stored wand should play the same sound when the charge starts");
            StaffBeltHeldCast.cancel(player);

            speed.addTransientModifier(new AttributeModifier(
                    ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "test_slow_charge_sound"),
                    0.5 / fastSpeed - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            int baseDuration = spell.getConfig().chargeTime().orElseThrow();
            pitches.clear();
            helper.assertTrue(StaffBeltCast.tryCast(player) && pitches.isEmpty(),
                    "A slow wand should delay the sound instead of playing it at the start");
            StaffBeltHeldCast.cancel(player);
            for (int tick = 0; tick < baseDuration; tick++) {
                tickCharge(player);
            }
            helper.assertTrue(pitches.isEmpty(), "Cancelling a slow charge should discard its delayed sound");
            helper.assertTrue(StaffBeltCast.tryCast(player), "A slow charge should start again after cancellation");
            advanceToRelease(player);
            helper.assertTrue(pitches.size() == 1, "The delayed sound should play before the spell releases");
            tickCharge(player);
            helper.assertTrue(pitches.size() == 1, "Completing the spell should not play the charge sound again");
        } finally {
            StaffBeltHeldCast.cancel(player);
            NeoForge.EVENT_BUS.unregister(listener);
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void continuousOnlyAppliesPaidTicksAndSettlesAtEnd(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        var wand = initializedWand(player);
        var spell = SpellInit.SYLLAEZE.get();
        var belt = equipBelt(player, wand);
        equipSpell(player, spell);
        chargeMana(player);
        player.setItemInHand(InteractionHand.OFF_HAND, wand);
        long initial = (long) (MagicPerformanceHelper.getEffectiveCost(player, wand, spell) * 1000L);
        long perTick = (long) (MagicPerformanceHelper.getEffectiveContinuousCost(player, wand, spell) * 1000L);
        int cooldown = MagicPerformanceHelper.getEffectiveCooldown(player, wand, spell);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        BattleWrenchGameTests.setMana(player, initial + perTick - 1);
        player.setDeltaMovement(Vec3.ZERO);
        helper.assertTrue(StaffBeltCast.tryCast(player), "The spell can start pending its first tick");
        tickCharge(player);
        helper.assertTrue(player.getDeltaMovement().equals(Vec3.ZERO)
                        && BattleWrenchGameTests.mana(player) == initial + perTick - 1
                        && !player.getData(DataAttachmentInit.SPELL_COOLDOWNS).isCooldown(spell)
                        && ItemStack.matches(wand, StaffBeltItem.storedStaff(belt)),
                "A first tick that cannot pay both costs should have no effects or consumption");

        BattleWrenchGameTests.setMana(player, initial + 2 * perTick);
        helper.assertTrue(StaffBeltCast.tryCast(player), "The spell should start with enough mana");
        StaffBeltHeldCast.cancel(player);
        helper.assertTrue(BattleWrenchGameTests.mana(player) == initial + 2 * perTick
                        && !player.getData(DataAttachmentInit.SPELL_COOLDOWNS).isCooldown(spell)
                        && ItemStack.matches(wand, StaffBeltItem.storedStaff(belt)),
                "Releasing before the first tick should spend nothing");

        helper.assertTrue(StaffBeltCast.tryCast(player), "The movement spell should start again");
        tickCharge(player);
        helper.assertTrue(BattleWrenchGameTests.mana(player) == perTick && player.getDeltaMovement().lengthSqr() > 0
                        && !player.isUsingItem()
                        && player.getData(DataAttachmentInit.SPELL_CHARGE).spell().isEmpty(),
                "The first paid tick should spend both costs and apply movement without vanilla use or a charge gauge");
        tickCharge(player);
        helper.assertTrue(BattleWrenchGameTests.mana(player) == 0
                        && ItemStack.matches(wand, StaffBeltItem.storedStaff(belt)),
                "The next tick should use only its running cost and defer wear");
        player.setDeltaMovement(Vec3.ZERO);
        tickCharge(player);
        StaffBeltHeldCast.cancel(player);
        var used = StaffBeltItem.storedStaff(belt);
        helper.assertTrue(player.getDeltaMovement().equals(Vec3.ZERO)
                        && player.getData(DataAttachmentInit.SPELL_COOLDOWNS).get(spell).length() == cooldown
                        && used.getDamageValue() == 1
                        && ComponentHelper.getProgression(used) == ComponentHelper.getProgression(wand) + 1,
                "Mana exhaustion should prevent another effect and settle wear, progression and cooldown once");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void continuousSprayBreaksLastDurabilityOnlyOnRelease(GameTestHelper helper) {
        verifyLastDurabilityOnRelease(helper, false);
        verifyLastDurabilityOnRelease(helper, true);
        helper.succeed();
    }

    private static void verifyLastDurabilityOnRelease(GameTestHelper helper, boolean held) {
        var player = BattleWrenchGameTests.attacker(helper);
        var wand = initializedWand(player);
        wand.setDamageValue(wand.getMaxDamage() - 2);
        var belt = equipBelt(player, held ? ItemStack.EMPTY : wand);
        if (held) {
            player.setItemInHand(InteractionHand.OFF_HAND, wand);
        }
        var target = BattleWrenchGameTests.cow(helper, 2.5, 2.6);
        equipSpell(player, SpellInit.FLUVALEN.get());
        chargeMana(player);

        helper.assertTrue(StaffBeltCast.tryCast(player), "The spray should start with one durability left");
        tickCharge(player);
        long manaAfterFirst = BattleWrenchGameTests.mana(player);
        tickCharge(player);
        var during = held ? wand : StaffBeltItem.storedStaff(belt);
        helper.assertTrue(target.getHealth() < 40 && BattleWrenchGameTests.mana(player) < manaAfterFirst
                        && !ComponentHelper.isBroken(during) && during.getDamageValue() == wand.getMaxDamage() - 2,
                "A spray should hit and continue while the last durability is still deferred");
        StaffBeltHeldCast.cancel(player);
        var after = held ? wand : StaffBeltItem.storedStaff(belt);
        helper.assertTrue(ComponentHelper.isBroken(after) && after.getDamageValue() == wand.getMaxDamage() - 1,
                "Only ending the spray should break the wand");
        target.discard();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void continuousSettlesTheOriginalWandAfterHandAndHotbarSwaps(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        equipBelt(player, ItemStack.EMPTY);
        var spell = SpellInit.SYLLAEZE.get();
        equipSpell(player, spell);
        var wand = initializedWand(player);
        var other = initializedWand(player);
        chargeMana(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        player.getInventory().setItem(1, other);

        helper.assertTrue(StaffBeltCast.tryCast(player), "The held wand should start a continuous spell");
        tickCharge(player);
        player.getInventory().selected = 1;
        tickCharge(player);
        helper.assertTrue(wand.getDamageValue() == 1 && other.getDamageValue() == 0,
                "A hotbar switch should charge only the wand in the original slot");
        player.getData(DataAttachmentInit.SPELL_COOLDOWNS).update(spell, 0);
        player.getData(DataAttachmentInit.SPELL_COOLDOWNS).tick();

        helper.assertTrue(StaffBeltCast.tryCast(player), "The other wand should start after the cooldown");
        tickCharge(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, other);
        tickCharge(player);
        helper.assertTrue(other.getDamageValue() == 1 && wand.getDamageValue() == 1,
                "A hand swap should still settle the original wand once");
        player.getData(DataAttachmentInit.SPELL_COOLDOWNS).update(spell, 0);
        player.getData(DataAttachmentInit.SPELL_COOLDOWNS).tick();

        helper.assertTrue(StaffBeltCast.tryCast(player), "The offhand wand should start again");
        tickCharge(player);
        int progression = ComponentHelper.getProgression(other);
        long mana = BattleWrenchGameTests.mana(player);
        var replacement = other.copy();
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.getInventory().setItem(Inventory.getSelectionSize(), replacement);
        tickCharge(player);
        helper.assertTrue(other.getDamageValue() == 1 && replacement.getDamageValue() == 1
                        && ComponentHelper.getProgression(other) == progression
                        && ComponentHelper.getProgression(replacement) == progression
                        && BattleWrenchGameTests.mana(player) == mana
                        && player.getData(DataAttachmentInit.SPELL_COOLDOWNS).isCooldown(spell),
                "An equivalent copy in the inventory should leave both stacks untouched and still apply cooldown");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void continuousSettlesTheWandMovedByPickBlock(GameTestHelper helper) {
        var player = BattleWrenchGameTests.attacker(helper);
        equipBelt(player, ItemStack.EMPTY);
        var spell = SpellInit.SYLLAEZE.get();
        equipSpell(player, spell);
        chargeMana(player);
        var inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            inventory.setItem(slot, new ItemStack(Items.DIRT));
        }
        var wand = initializedWand(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        int pickedSlot = Inventory.getSelectionSize();
        inventory.setItem(pickedSlot, new ItemStack(Items.STONE));
        int progression = ComponentHelper.getProgression(wand);

        helper.assertTrue(StaffBeltCast.tryCast(player), "The pick-block fixture should start channeling");
        tickCharge(player);
        long mana = BattleWrenchGameTests.mana(player);
        inventory.pickSlot(pickedSlot);
        helper.assertTrue(inventory.getItem(pickedSlot) == wand && wand.getDamageValue() == 0,
                "Picking a block should move the original wand out of the hotbar before settlement");
        tickCharge(player);
        tickCharge(player);
        helper.assertTrue(wand.getDamageValue() == 1 && ComponentHelper.getProgression(wand) == progression + 1
                        && BattleWrenchGameTests.mana(player) == mana
                        && player.getData(DataAttachmentInit.SPELL_COOLDOWNS).isCooldown(spell),
                "Ending the cast should settle the relocated wand exactly once");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void continuousSettlesBeforeDroppingTheSourceWand(GameTestHelper helper) {
        verifySettledDrop(helper, false);
        verifySettledDrop(helper, true);

        var player = BattleWrenchGameTests.attacker(helper);
        var wand = initializedWand(player);
        var belt = equipBelt(player, wand);
        equipSpell(player, SpellInit.SYLLAEZE.get());
        chargeMana(player);
        helper.assertTrue(StaffBeltCast.tryCast(player), "The stored wand should start channeling");
        tickCharge(player);
        long mana = BattleWrenchGameTests.mana(player);
        helper.assertTrue(player.drop(false), "The unrelated main-hand item should drop normally");
        tickCharge(player);
        helper.assertTrue(BattleWrenchGameTests.mana(player) < mana
                        && ItemStack.matches(wand, StaffBeltItem.storedStaff(belt)),
                "Dropping another item should leave the stored wand channeling without early wear");
        StaffBeltHeldCast.cancel(player);
        helper.succeed();
    }

    private static void verifySettledDrop(GameTestHelper helper, boolean wholeStack) {
        var player = BattleWrenchGameTests.attacker(helper);
        equipBelt(player, ItemStack.EMPTY);
        var spell = SpellInit.SYLLAEZE.get();
        equipSpell(player, spell);
        var wand = initializedWand(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        int progression = ComponentHelper.getProgression(wand);
        chargeMana(player);
        helper.assertTrue(StaffBeltCast.tryCast(player), "The drop fixture should start channeling");
        tickCharge(player);
        long mana = BattleWrenchGameTests.mana(player);
        helper.assertTrue(player.drop(wholeStack), "The casting wand should be dropped");
        var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3),
                entity -> entity.getItem().is(ItemInit.WAND.get()));
        helper.assertTrue(drops.size() == 1, "Exactly one wand should be dropped");
        var dropped = drops.getFirst().getItem();
        tickCharge(player);
        helper.assertTrue(dropped.getDamageValue() == 1 && ComponentHelper.getProgression(dropped) == progression + 1
                        && BattleWrenchGameTests.mana(player) == mana
                        && player.getData(DataAttachmentInit.SPELL_COOLDOWNS).isCooldown(spell),
                "The actual dropped wand should carry its settled wear and progression");
        drops.getFirst().discard();
    }

    private static void assertChargeCancelled(GameTestHelper helper, FakePlayer player, ItemStack belt,
                                              ItemStack expectedWand, long mana, String reason) {
        tickCharge(player);
        helper.assertTrue(player.getData(DataAttachmentInit.SPELL_CHARGE).spell().isEmpty()
                        && !player.getData(DataAttachmentInit.SPELL_COOLDOWNS).isCooldown(SpellInit.FULGENZA.get())
                        && BattleWrenchGameTests.mana(player) == mana
                        && ItemStack.matches(expectedWand, StaffBeltItem.storedStaff(belt)),
                "Cancelling should clear the gauge without firing or spending resources: " + reason);
    }

    private static void chargeMana(FakePlayer player) {
        Objects.requireNonNull(player.getAttribute(AttributeInit.MAX_MANA)).setBaseValue(1000);
        BattleWrenchGameTests.setMana(player, 700_000);
    }

    private static void advanceToRelease(FakePlayer player) {
        int remaining = player.getData(DataAttachmentInit.SPELL_CHARGE).charge().remaining();
        for (int tick = 2; tick < remaining; tick++) {
            tickCharge(player);
        }
    }

    private static void tickCharge(FakePlayer player) {
        StaffBeltHeldCast.onPlayerTick(new PlayerTickEvent.Post(player));
    }

    private static ItemStack makeWand() {
        return makeWand(MaterialInit.IRON.get());
    }

    private static ItemStack makeWand(ToolMaterial binding) {
        return SynthesisedToolGenerator.generateTool(ToolTypeInit.WAND.get(), MaterialInit.ALCHECRYSITE.get(),
                MaterialInit.SNOW.get(), MaterialInit.IRON.get(), binding);
    }

    private static ItemStack initializedWand(FakePlayer player) {
        return initializedWand(player, makeWand());
    }

    private static ItemStack initializedWand(FakePlayer player, ItemStack wand) {
        var item = (WandItem) wand.getItem();
        item.reloadComponent(player, player.level(), wand);
        item.reloadComponent(player, player.level(), wand);
        return wand;
    }

    private static ItemStack equipBelt(FakePlayer player, ItemStack staff) {
        var belt = ItemRegistry.ISOLATED_STAFF_CAST_BELT.toStack();
        belt.set(ItemRegistry.STORED_STAFF, ItemContainerContents.fromItems(List.of(staff)));
        equip(player, "belt", belt);
        return belt;
    }

    private static ItemStack equipSpell(FakePlayer player, ISpell spell) {
        var threadbound = new ItemStack(ItemInit.ARCANE_ENGINEERING_COMPENDIUM.get());
        threadbound.set(ComponentInit.SPELL_COMPONENT, new SpellComponent(List.of(spell), 0));
        equip(player, "threadbound", threadbound);
        return threadbound;
    }

    private static void equip(FakePlayer player, String slot, ItemStack stack) {
        CuriosApi.getCuriosInventory(player).orElseThrow().getStacksHandler(slot).orElseThrow()
                .getStacks().setStackInSlot(0, stack);
    }

    private static List<String> wrenchTooltip(FakePlayer player, ItemStack wrench) {
        return wrench.getTooltipLines(Item.TooltipContext.EMPTY, player, TooltipFlag.NORMAL).stream()
                .map(Component::getString).toList();
    }

    private static void assertRejected(GameTestHelper helper, FakePlayer player, ItemStack belt, String reason) {
        long mana = BattleWrenchGameTests.mana(player);
        ItemStack before = StaffBeltItem.storedStaff(belt);
        helper.assertTrue(!StaffBeltCast.tryCast(player) && BattleWrenchGameTests.mana(player) == mana
                        && ItemStack.matches(before, StaffBeltItem.storedStaff(belt)),
                "A rejected cast should leave mana and the stored wand intact: " + reason);
    }
}
