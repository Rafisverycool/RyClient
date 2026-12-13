package com.altarmacro.render;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
import com.altarmacro.core.inventory.*;
import com.altarmacro.core.travel.*;
import com.altarmacro.dungeons.*;
import com.altarmacro.foraging.*;
import com.altarmacro.gui.*;
import com.altarmacro.gui.altar.*;
import com.altarmacro.gui.bazaar.*;
import com.altarmacro.gui.dungeons.*;
import com.altarmacro.gui.keys.*;
import com.altarmacro.gui.misc.*;
import com.altarmacro.gui.npc.*;
import com.altarmacro.gui.recorder.*;
import com.altarmacro.gui.rift.*;
import com.altarmacro.gui.scheduler.*;
import com.altarmacro.gui.skills.*;
import com.altarmacro.hunting.*;
import com.altarmacro.keys.*;
import com.altarmacro.mining.*;
import com.altarmacro.misc.*;
import com.altarmacro.npc.*;
import com.altarmacro.recorder.*;
import com.altarmacro.scheduler.*;
import com.altarmacro.*;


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
        return "hearth big item";
    }
}
