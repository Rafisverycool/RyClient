package com.ryclient.mining;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.mixin.KeyMappingAccessor;
import com.ryclient.pathfinding.Walker;
import com.ryclient.rotation.Rotator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Excavator macro (port of V5's ExcavatorMacro): gets glacite powder from the Fossil Excavator with suspicious scrap.
 * Not in the Dwarven Mines: /warp camp. Then walks to the excavator at 19 120 227, looks at it and right clicks it,
 * presses "Start Excavator", and in the excavator clicks lime tiles first, otherwise a random brown (dirt) tile.
 * Black tile: start again. Yellow tile: done, close and open it again. Clicked tiles wait 10 ticks before they count.
 */
public final class Excavator {
    private enum State { WAITING, OPENING, SETUP, EXCAVATING }

    private static final Vec3 SPOT = new Vec3(19.5, 120.0, 227.5);
    private static final Vec3 LOOK = new Vec3(19.0, 121.0, 227.0);
    private static final String GUI = "Fossil Excavator";

    private static boolean running;
    private static State state = State.WAITING;
    private static boolean inExcavator;
    private static int tickCount;
    private static final Map<Integer, Integer> blacklisted = new HashMap<>();
    private static int warpCooldown;
    public static String status = "";

    private Excavator() {
    }

    public static boolean running() {
        return running;
    }

    private static ModConfig.Mining cfg() {
        return ModConfig.get().mining;
    }

    public static void toggle(Minecraft mc) {
        if (running) {
            stop(mc, "Disabled");
        } else {
            running = true;
            state = State.OPENING;
            warpCooldown = 0;
            tickCount = cfg().excavatorDelay;
            AltarMacro.say(mc, ChatFormatting.GREEN, "Excavator macro: Enabled");
        }
    }

    public static void stop(Minecraft mc, String why) {
        if (!running) {
            return;
        }
        running = false;
        state = State.WAITING;
        inExcavator = false;
        blacklisted.clear();
        warpCooldown = 0;
        Walker.stop();
        Rotator.settle();
        status = "";
        if (why != null) {
            AltarMacro.say(mc, ChatFormatting.RED, "Excavator macro: " + why);
        }
    }

    public static void tick(Minecraft mc) {
        if (!running) {
            return;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) {
            return;
        }
        // updateBlacklistedSlots
        blacklisted.replaceAll((k, v) -> v - 1);
        blacklisted.values().removeIf(v -> v <= 0);

        if (handleAutoTravel(mc, p)) {
            return;
        }
        if (inExcavator && !InventoryHelper.screenTitleContains(mc, GUI)) {
            AltarMacro.say(mc, ChatFormatting.GRAY, "Excavator closed.");
            stop(mc, "Disabled");
            return;
        }
        status = state.name();
        switch (state) {
            case OPENING -> {
                if (mc.hitResult instanceof EntityHitResult && !inExcavator) {
                    KeyMappingAccessor k = (KeyMappingAccessor) mc.options.keyUse;
                    k.ryclient$setClickCount(k.ryclient$getClickCount() + 1); // Client.rightClick()
                    com.ryclient.core.Failsafes.expectMenu(3000L);
                    state = State.SETUP;
                } else {
                    if (Rotator.busy()) {
                        return;
                    }
                    float[] a = Rotator.anglesTo(p.getEyePosition(), LOOK);
                    Rotator.lookAt(a[0], a[1]);
                }
            }
            case SETUP -> {
                if (!InventoryHelper.screenTitleContains(mc, GUI)) {
                    return;
                }
                inExcavator = true;
                if (!clickDelay()) {
                    return;
                }
                int slot = InventoryHelper.findContainerSlot(mc, "Start Excavator");
                if (slot >= 0) {
                    InventoryHelper.click(mc, slot, 2, ContainerInput.CLONE); // middle click
                }
                state = State.EXCAVATING;
            }
            case EXCAVATING -> {
                if (!InventoryHelper.screenTitleContains(mc, GUI) || p.containerMenu == null) {
                    return;
                }
                List<Integer> brown = new ArrayList<>();
                int size = Math.min(54, p.containerMenu.slots.size());
                for (int i = 0; i < size; i++) {
                    if (blacklisted.containsKey(i)) {
                        continue;
                    }
                    ItemStack st = p.containerMenu.getSlot(i).getItem();
                    if (st.isEmpty()) {
                        continue;
                    }
                    String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
                    if (id.contains("black_stained")) {
                        state = State.SETUP;
                        return;
                    }
                    if (id.contains("yellow_stained")) {
                        p.closeContainer();
                        inExcavator = false;
                        state = State.OPENING;
                        return;
                    }
                    if (id.contains("lime_stained")) {
                        if (!clickDelay()) {
                            return;
                        }
                        InventoryHelper.click(mc, i, 0, ContainerInput.PICKUP);
                        blacklisted.put(i, 10);
                        return;
                    }
                    if (id.contains("brown_stained")) {
                        brown.add(i);
                    }
                }
                if (!brown.isEmpty()) {
                    int pick = brown.get(ThreadLocalRandom.current().nextInt(brown.size()));
                    if (!clickDelay()) {
                        return;
                    }
                    InventoryHelper.click(mc, pick, 0, ContainerInput.PICKUP);
                    blacklisted.put(pick, 10);
                }
            }
            default -> {
            }
        }
    }

    private static boolean handleAutoTravel(Minecraft mc, LocalPlayer p) {
        String area = com.ryclient.npc.NpcFinder.area(mc);
        if (area == null || !area.contains("Dwarven Mines")) {
            if (mc.gui.screen() != null) {
                p.closeContainer();
            }
            Walker.stop();
            Rotator.settle();
            status = "Warping to the Dwarven Mines";
            if (warpCooldown > 0) {
                warpCooldown--;
                return true;
            }
            com.ryclient.core.Failsafes.expectMove(15000L);
            p.connection.sendCommand("warp camp");
            Log.log("excavator", "not in the Dwarven Mines (%s): /warp camp", area);
            warpCooldown = 70;
            return true;
        }
        warpCooldown = 0;
        if (p.position().distanceTo(SPOT) > 3.0) {
            walking = true;
            if (mc.gui.screen() != null) {
                p.closeContainer();
            }
            status = "Walking to the excavator";
            Walker.Status s = Walker.walkTo(mc, p, SPOT, 1.0, null);
            if (s == Walker.Status.ARRIVED) {
                state = State.OPENING;
            } else if (s == Walker.Status.FAILED) {
                stop(mc, "can't find a way to the excavator");
            }
            return true;
        }
        if (walking) {
            walking = false;
            Walker.stop(); // close enough: let go of the keys
            state = State.OPENING;
        }
        return false;
    }

    private static boolean walking;

    private static boolean clickDelay() {
        if (cfg().excavatorNoDelay) {
            return true;
        }
        if (tickCount > 0) {
            tickCount--;
            return false;
        }
        tickCount = cfg().excavatorDelay;
        return true;
    }
}
