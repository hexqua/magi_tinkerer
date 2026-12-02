package jp.aquafactory.magitinkerer.registry;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.staffbelt.StaffBeltItem;
import jp.aquafactory.magitinkerer.item.travel.TravelItem;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchItem;
import jp.aquafactory.magitinkerer.item.wrench.MagiWrenchItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.stln.magitech.content.item.tooltip_item.HintTooltipTextManaContainerBlockItem;
import net.stln.magitech.content.item.tooltip_item.TooltipTextBlockItem;
import net.stln.magitech.content.item.tooltip_item.TooltipTextItem;

public final class ItemRegistry {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MagiTinkerer.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MagiTinkerer.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> STORED_STAFF =
            COMPONENTS.register("stored_staff", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(ItemContainerContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC).build());

    public static final DeferredItem<BlockItem> MANEUVERING_COATED_GLASS = glassItem(BlockRegistry.MANEUVERING_COATED_GLASS);
    public static final DeferredItem<BlockItem> MANEUVERING_COATED_GLASS_PANE =
            glassItem(BlockRegistry.MANEUVERING_COATED_GLASS_PANE);
    public static final DeferredItem<BlockItem> RESTRAINT_COATED_GLASS = glassItem(BlockRegistry.RESTRAINT_COATED_GLASS);
    public static final DeferredItem<BlockItem> RESTRAINT_COATED_GLASS_PANE =
            glassItem(BlockRegistry.RESTRAINT_COATED_GLASS_PANE);
    public static final DeferredItem<Item> DURUSIUM_INGOT = ITEMS.registerItem("durusium_ingot", TooltipTextItem::new);

    public static final DeferredItem<BlockItem> MENDER_ITEM = ITEMS.registerItem(BlockRegistry.MENDER.getId().getPath(),
            properties -> new HintTooltipTextManaContainerBlockItem(BlockRegistry.MENDER.get(), properties));

    public static final DeferredItem<TravelItem> SIGNUM_THREAD = ITEMS.registerItem("signum_thread",
            properties -> new TravelItem(properties, TravelItem.Kind.THREAD));
    public static final DeferredItem<TravelItem> SPATIAL_MIRROR = ITEMS.registerItem("spatial_distortion_mirror",
            properties -> new TravelItem(properties, TravelItem.Kind.SPATIAL));
    public static final DeferredItem<TravelItem> DIMENSIONAL_MIRROR = ITEMS.registerItem("dimension_distortion_mirror",
            properties -> new TravelItem(properties, TravelItem.Kind.DIMENSIONAL));

    public static final DeferredItem<MagiWrenchItem> WRENCH = ITEMS.registerItem("magi_wrench", MagiWrenchItem::new);
    public static final DeferredItem<BattleWrenchItem> BATTLE_WRENCH =
            ITEMS.registerItem("battle_wrench", BattleWrenchItem::new);
    public static final DeferredItem<StaffBeltItem> ISOLATED_STAFF_CAST_BELT =
            ITEMS.registerItem("isolated_staff_cast_belt", properties -> new StaffBeltItem(properties.stacksTo(1)));

    private ItemRegistry() {
    }

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        ITEMS.register(bus);
    }

    private static DeferredItem<BlockItem> glassItem(DeferredBlock<?> block) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new TooltipTextBlockItem(block.get(), properties));
    }
}
