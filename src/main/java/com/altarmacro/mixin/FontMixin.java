package com.altarmacro.mixin;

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


import com.altarmacro.core.TextFilter;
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
    private String hearth$filterString(String var1) {
        return TextFilter.apply(var1);
    }

    @ModifyVariable(
        method = {"prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private FormattedCharSequence hearth$filterSeq(FormattedCharSequence var1) {
        return TextFilter.apply(var1);
    }

    @ModifyVariable(
        method = {"width(Ljava/lang/String;)I"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private String hearth$widthString(String var1) {
        return TextFilter.apply(var1);
    }

    @ModifyVariable(
        method = {"width(Lnet/minecraft/util/FormattedCharSequence;)I"},
        at = {@At("HEAD")},
        argsOnly = true,
        ordinal = 0
    )
    private FormattedCharSequence hearth$widthSeq(FormattedCharSequence var1) {
        return TextFilter.apply(var1);
    }
}
