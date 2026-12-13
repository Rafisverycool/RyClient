package com.ryclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ryclient.visuals.ItemChanger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Item changer (Visuals): size / offset / turn of the item you hold in first person. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HeldItemMixin {
    @WrapOperation(
        method = "submitArmWithItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"),
        require = 0
    )
    private void ryclient$heldItem(
        ItemStackRenderState state, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline,
        Operation<Void> original, @Local(argsOnly = true) InteractionHand hand
    ) {
        pose.pushPose();
        boolean right = Minecraft.getInstance().options.mainHand().get() == HumanoidArm.RIGHT;
        ItemChanger.handTransform(pose, hand, (hand == InteractionHand.MAIN_HAND) != right);
        original.call(state, pose, out, light, overlay, outline);
        pose.popPose();
    }
}
