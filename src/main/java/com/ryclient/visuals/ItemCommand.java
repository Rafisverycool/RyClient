package com.ryclient.visuals;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.RyClient;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** /ry item: open the item changer, or swap / reset the held item's look from chat. */
public final class ItemCommand {
    /** Set by /ry item; the tick loop opens the changer once chat has closed. */
    public static volatile boolean openNow;

    private ItemCommand() {
    }

    private static ItemStack held(Minecraft mc) {
        return mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandItem();
    }

    public static LiteralArgumentBuilder<FabricClientCommandSource> command(String name) {
        return ClientCommands.literal(name)
            .executes(c -> {
                // opened next tick: the chat box is still closing right now and would close it again
                openNow = true;
                return 1;
            })
            .then(ClientCommands.literal("reset").executes(c -> {
                Minecraft mc = Minecraft.getInstance();
                ItemChanger.unswap(held(mc));
                AltarMacro.say(mc, ChatFormatting.GRAY, "Item changer: the held item looks normal again.");
                return 1;
            }))
            .then(ClientCommands.literal("hand").then(ClientCommands.literal("reset").executes(c -> {
                ItemChanger.resetHand();
                AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "Item changer: held item size/position reset.");
                return 1;
            })))
            .then(ClientCommands.literal("list").executes(c -> {
                Minecraft mc = Minecraft.getInstance();
                var swaps = ItemChanger.cfg().itemSwaps;
                AltarMacro.say(mc, ChatFormatting.AQUA, "Item changer: " + swaps.size() + " swapped item" + (swaps.size() == 1 ? "" : "s"));
                swaps.forEach((k, v) -> AltarMacro.say(mc, ChatFormatting.GRAY, " " + k + " -> " + v.replace("minecraft:", "")));
                return 1;
            }))
            .then(ClientCommands.literal("clear").executes(c -> {
                ItemChanger.cfg().itemSwaps.clear();
                RyClient.config().save();
                AltarMacro.say(Minecraft.getInstance(), ChatFormatting.GRAY, "Item changer: all swaps cleared.");
                return 1;
            }))
            .then(ClientCommands.argument("look", StringArgumentType.greedyString()).executes(c -> {
                Minecraft mc = Minecraft.getInstance();
                String to = StringArgumentType.getString(c, "look");
                ItemStack stack = held(mc);
                if (stack.isEmpty()) {
                    AltarMacro.say(mc, ChatFormatting.RED, "Item changer: hold the item you want to change.");
                } else if (ItemChanger.swap(stack, to)) {
                    AltarMacro.say(mc, ChatFormatting.GREEN, "Item changer: " + ItemChanger.key(stack) + " now looks like " + to + ".");
                } else {
                    AltarMacro.say(mc, ChatFormatting.RED, "Item changer: no item called \"" + to + "\" (use names like diamond_sword).");
                }
                return 1;
            }));
    }
}
