package com.ryclient.mixin;

import com.ryclient.visuals.ItemChanger;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Item changer: shows your custom name (client side only) for an item you renamed. */
@Mixin(ItemStack.class)
public abstract class ItemNameMixin {
    @Inject(method = {"getHoverName", "getStyledHoverName"}, at = @At("HEAD"), cancellable = true, require = 0)
    private void ryclient$name(CallbackInfoReturnable<Component> cir) {
        Component c = ItemChanger.customName((ItemStack) (Object) this);
        if (c != null) {
            cir.setReturnValue(c);
        }
    }
}
