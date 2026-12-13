package com.ryclient.render;

import com.mojang.blaze3d.platform.Lighting.Entry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;

public class BigItemRenderer extends PictureInPictureRenderer<BigItemState> {
    @Override
    public Class<BigItemState> getRenderStateClass() {
        return BigItemState.class;
    }

    protected void renderToTexture(BigItemState var1, PoseStack var2, SubmitNodeCollector var3) {
        var2.scale(1.0F, -1.0F, -1.0F);
        Minecraft.getInstance().gameRenderer.lighting().setupFor(var1.item().usesBlockLight() ? Entry.ITEMS_3D : Entry.ITEMS_FLAT);
        var1.item().submit(var2, var3, 15728880, OverlayTexture.NO_OVERLAY, 0);
    }

    @Override
    protected float getTranslateY(int var1, int var2) {
        return var1 / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "ryclient big item";
    }
}
