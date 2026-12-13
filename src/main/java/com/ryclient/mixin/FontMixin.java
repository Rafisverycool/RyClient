package com.ryclient.mixin;

import com.ryclient.core.TextFilter;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Font.class})
public abstract class FontMixin {
    @ModifyVariable(
        method = {"prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private String ryclient$filterString(String var1) {
        return TextFilter.apply(var1);
    }

    @ModifyVariable(
        method = {"prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private FormattedCharSequence ryclient$filterSeq(FormattedCharSequence var1) {
        return TextFilter.apply(var1);
    }

    @ModifyVariable(
        method = {"width(Ljava/lang/String;)I"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private String ryclient$widthString(String var1) {
        return TextFilter.apply(var1);
    }

    @ModifyVariable(
        method = {"width(Lnet/minecraft/util/FormattedCharSequence;)I"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private FormattedCharSequence ryclient$widthSeq(FormattedCharSequence var1) {
        return TextFilter.apply(var1);
    }
}
