package com.altarmacro.core.inventory;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
import com.altarmacro.core.*;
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


import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;

public final class SignHelper {
    private static Field messagesField;

    private SignHelper() {
    }

    public static boolean isOpen(Minecraft var0) {
        return var0.gui.screen() instanceof AbstractSignEditScreen;
    }

    private static String[] messages(AbstractSignEditScreen var0) throws ReflectiveOperationException {
        if (messagesField == null) {
            messagesField = AbstractSignEditScreen.class.getDeclaredField("messages");
            messagesField.setAccessible(true);
        }

        return (String[])messagesField.get(var0);
    }

    public static boolean submit(Minecraft var0, String var1) {
        if (var0.gui.screen() instanceof AbstractSignEditScreen var2) {
            try {
                messages(var2)[0] = var1;
            } catch (ReflectiveOperationException var4) {
                AltarMacroClient.LOGGER.error("Couldn't write to the sign", var4);
                return false;
            }

            var2.onClose();
            return true;
        } else {
            return false;
        }
    }

    public static String[] lines(Minecraft var0) {
        if (var0.gui.screen() instanceof AbstractSignEditScreen var1) {
            try {
                return (String[])messages(var1).clone();
            } catch (ReflectiveOperationException var3) {
                return new String[0];
            }
        } else {
            return new String[0];
        }
    }
}
