package com.ryclient.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({KeyMapping.class})
public interface KeyMappingAccessor {
    @Accessor("clickCount")
    int ryclient$getClickCount();

    @Accessor("clickCount")
    void ryclient$setClickCount(int var1);

    @Accessor("key")
    com.mojang.blaze3d.platform.InputConstants.Key ryclient$getKey();
}
