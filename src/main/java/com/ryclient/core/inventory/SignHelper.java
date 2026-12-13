package com.ryclient.core.inventory;

import com.ryclient.RyClient;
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
                RyClient.LOGGER.error("Couldn't write to the sign", var4);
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
