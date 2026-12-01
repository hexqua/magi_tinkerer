package jp.aquafactory.magitinkerer.client.item.wrench;

import jp.aquafactory.magitinkerer.MagiTinkerer;
import jp.aquafactory.magitinkerer.item.wrench.BattleWrenchItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.function.Consumer;

public final class BattleWrenchRenderer extends GeoItemRenderer<BattleWrenchItem> {
    private BattleWrenchRenderer() {
        super(new Model());
    }

    public static void create(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private BattleWrenchRenderer renderer;

            @Override
            public BattleWrenchRenderer getGeoItemRenderer() {
                if (renderer == null) {
                    renderer = new BattleWrenchRenderer();
                }
                return renderer;
            }
        });
    }

    private static final class Model extends GeoModel<BattleWrenchItem> {
        @Override
        public ResourceLocation getModelResource(BattleWrenchItem item) {
            return ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "geo/battle_wrench.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(BattleWrenchItem item) {
            return ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "textures/geo/battle_wrench.png");
        }

        @Override
        public ResourceLocation getAnimationResource(BattleWrenchItem item) {
            return ResourceLocation.fromNamespaceAndPath(MagiTinkerer.MOD_ID, "animations/battle_wrench.animation.json");
        }
    }
}
