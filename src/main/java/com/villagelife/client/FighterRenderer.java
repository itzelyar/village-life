package com.villagelife.client;

import com.villagelife.VillageLife;
import com.villagelife.entity.Fighter;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.Identifier;

/** Draws the Fighter with its armor and the items in both hands (sword + shield). */
public class FighterRenderer extends HumanoidMobRenderer<Fighter, FighterRenderState, FighterModel> {
    private static final Identifier TEXTURE = VillageLife.id("textures/entity/fighter.png");

    public FighterRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new FighterModel(ctx.bakeLayer(FighterModel.LAYER)), 0.5F);
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, ctx.getModelSet(), HumanoidModel::new),
                ctx.getEquipmentRenderer()));
    }

    @Override
    public FighterRenderState createRenderState() {
        return new FighterRenderState();
    }

    @Override
    public Identifier getTextureLocation(FighterRenderState state) {
        return TEXTURE;
    }
}
