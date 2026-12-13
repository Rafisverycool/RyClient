package com.ryclient.core.inventory;

import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.core.inventory.SequenceRunner.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Moving items: shift-clicks, spreading items across a grid, taking crafted output. */
public final class InventoryMoves {
    private InventoryMoves() {
    }

    static SequenceRunner.StepResult place(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            s.failReason = "no GUI open";
            return SequenceRunner.StepResult.FAIL;
        } else {
            if (s.placeCount < 0) {
                if (var2.count > 0) {
                    s.placeCount = var2.count;
                } else {
                    int var3 = Math.max(1, var2.unit);
                    int var4 = InventoryHelper.count(var1.player, var2.value);
                    int var5 = Math.min(var4 / Math.max(1, var2.slots.size()), 64);
                    s.placeCount = var5 / var3 * var3;
                    if (s.placeCount <= 0) {
                        s.failReason = "not enough \"" + var2.value + "\" (have " + var4 + ", need " + var3 * var2.slots.size() + ")";
                        return SequenceRunner.StepResult.FAIL;
                    }
                }
            }

            if (s.placeSlotIdx >= var2.slots.size()) {
                if (!InventoryHelper.carried(var1).isEmpty() && s.pickedFrom >= 0) {
                    InventoryHelper.click(var1, s.pickedFrom, 0, ContainerInput.PICKUP);
                }

                return SequenceRunner.StepResult.NEXT;
            } else {
                if (InventoryHelper.carried(var1).isEmpty()) {
                    int var6 = InventoryHelper.findPlayerSlotInMenu(var1, var2.value);
                    if (var6 < 0) {
                        s.failReason = "ran out of \"" + var2.value + "\" while placing";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    s.pickedFrom = var6;
                    InventoryHelper.click(var1, var6, 0, ContainerInput.PICKUP);
                } else {
                    InventoryHelper.click(var1, var2.slots.get(s.placeSlotIdx), 1, ContainerInput.PICKUP);
                    s.placedInSlot++;
                    if (s.placedInSlot >= s.placeCount) {
                        s.placedInSlot = 0;
                        s.placeSlotIdx++;
                    }
                }

                paceClick(s);
                return SequenceRunner.StepResult.WAIT;
            }
        }
    }

    static void paceClick(SequenceRunner s) {
        double var1 = Math.max(1.0, Math.min(20.0, s.cfg.placeClicksPerSecond));
        double var3 = s.cfg.randomDelayTicks > 0 ? 0.75 + ThreadLocalRandom.current().nextDouble() * 0.5 : 1.0;
        s.clickAccumulator += 20.0 / var1 * var3;
        int var5 = (int)s.clickAccumulator;
        s.clickAccumulator -= var5;
        s.cooldown = Math.max(0, var5 - 1);
    }

    static SequenceRunner.StepResult shiftClickUntilNoGain(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        String var3 = StepLookup.resolve(s, var1, var2.watch != null && !var2.watch.isBlank() ? var2.watch : var2.value);
        int var4 = var1.player == null ? 0 : InventoryHelper.count(var1.player, var3);
        if (s.scPhase == 1) {
            if (SignHelper.isOpen(var1)) {
                SignHelper.submit(var1, String.valueOf(s.amountToCraft));
                s.scPhase = 2;
                s.scTick = s.stepTicks;
                s.leftClicks = 0;
                s.cooldown = s.cfg.actionDelayTicks + 6;
                return SequenceRunner.StepResult.WAIT;
            } else if (s.stepTicks - s.scTick > s.cfg.guiTimeoutTicks) {
                s.failReason = "the Supercraft amount sign never opened";
                return SequenceRunner.StepResult.FAIL;
            } else {
                return SequenceRunner.StepResult.WAIT;
            }
        } else if (InventoryHelper.containerScreen(var1) == null) {
            if (s.scPhase == 0 && s.gained > 0) {
                return SequenceRunner.StepResult.NEXT;
            } else if (s.stepTicks - s.scTick <= s.cfg.guiTimeoutTicks) {
                return SequenceRunner.StepResult.WAIT;
            } else {
                s.failReason = s.scPhase == 0 ? "the recipe menu never opened" : "the recipe menu didn't come back after the sign";
                return SequenceRunner.StepResult.FAIL;
            }
        } else {
            int var5 = InventoryHelper.findContainerSlotByText(var1, StepLookup.resolve(s, var1, var2.value));
            if (var5 < 0) {
                if (s.stepTicks - s.scTick > s.cfg.guiTimeoutTicks / 2) {
                    s.failReason = "no \"" + var2.value + "\" button (name or lore)";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else if (s.scPhase == 2) {
                InventoryHelper.click(var1, var5, 0, ContainerInput.PICKUP);
                s.leftClicks++;
                s.countBefore = var4;
                s.scPhase = 3;
                s.scTick = s.stepTicks;
                s.cooldown = s.cfg.actionDelayTicks + 6 + s.cfg.jitter();
                return SequenceRunner.StepResult.WAIT;
            } else if (s.scPhase == 3) {
                if (var4 > s.countBefore) {
                    s.gained = s.gained + (var4 - s.countBefore);
                    s.scPhase = 0;
                    s.scTick = s.stepTicks;
                    AltarMacro.say(var1, ChatFormatting.GRAY, "Supercrafted " + (var4 - s.countBefore) + "x " + var3 + ".");
                    s.cooldown = s.cfg.actionDelayTicks + 4;
                    return SequenceRunner.StepResult.WAIT;
                } else if (s.stepTicks - s.scTick < 20) {
                    return SequenceRunner.StepResult.WAIT;
                } else if (s.leftClicks < 2) {
                    s.scPhase = 2;
                    return SequenceRunner.StepResult.WAIT;
                } else {
                    s.scPhase = 0;
                    if (s.gained > 0) {
                        return SequenceRunner.StepResult.NEXT;
                    } else {
                        s.failReason = "clicked the Supercraft pickaxe twice and nothing was crafted";
                        return SequenceRunner.StepResult.FAIL;
                    }
                }
            } else {
                ItemStack var6 = InventoryHelper.slotItem(var1, var5);
                List<String> var7 = InventoryHelper.lore(var6);
                if (var7.stream().anyMatch(var0 -> var0.toLowerCase(Locale.ROOT).contains("missing ingredients"))) {
                    if (s.gained > 0) {
                        AltarMacro.say(var1, ChatFormatting.GRAY, "Crafted " + s.gained + "x " + var3 + ".");
                        return SequenceRunner.StepResult.NEXT;
                    } else {
                        StringBuilder var22 = new StringBuilder();

                        for (String var24 : var7) {
                            if (var24.matches(".*\\d[\\d,]*/\\d[\\d,]*.*") && !var24.contains("✔")) {
                                String var11 = var24.replaceAll("^[^0-9]*", "").trim();
                                var22.append(var22.isEmpty() ? "" : ", ").append(var11);
                            }
                        }

                        s.failReason = "missing ingredients" + (var22.isEmpty() ? "" : ": " + var22);
                        AltarMacro.say(var1, ChatFormatting.RED, "Supercraft: " + s.failReason);
                        return SequenceRunner.StepResult.NEXT;
                    }
                } else {
                    Matcher var8 = Pattern.compile("\\(([\\d,]+)x craft").matcher(InventoryHelper.name(var6));
                    int var9 = var8.find() ? Integer.parseInt(var8.group(1).replace(",", "")) : 1;
                    long var10 = Long.MAX_VALUE;
                    Pattern var12 = Pattern.compile("([\\d,]+)\\s*/\\s*([\\d,]+)");

                    for (String var14 : var7) {
                        Matcher var15 = var12.matcher(var14);
                        if (var15.find()) {
                            long var16 = Long.parseLong(var15.group(1).replace(",", ""));
                            long var18 = Long.parseLong(var15.group(2).replace(",", ""));
                            long var20 = Math.max(1L, var18 / Math.max(1, var9));
                            var10 = Math.min(var10, var16 / var20);
                        }
                    }

                    if (var10 == Long.MAX_VALUE) {
                        var10 = var9;
                    }

                    int var25 = InventoryHelper.freeSlots(var1.player);
                    int var26 = (int)Math.min(var10, var25 * 64L);
                    if (var10 <= 0L || s.repeatsDone > 40) {
                        AltarMacro.say(var1, ChatFormatting.GRAY, "Crafted " + s.gained + "x " + var3 + ".");
                        return SequenceRunner.StepResult.NEXT;
                    } else if (var26 <= 0) {
                        s.failReason = "NO_SPACE:" + var10;
                        return SequenceRunner.StepResult.FAIL;
                    } else {
                        s.repeatsDone++;
                        s.amountToCraft = var26;
                        AltarMacro.say(
                            var1, ChatFormatting.GRAY, "Supercrafting " + var26 + "x " + var3 + " (materials for " + var10 + ", room for " + var25 * 64 + ")"
                        );
                        InventoryHelper.click(var1, var5, 1, ContainerInput.PICKUP);
                        s.scPhase = 1;
                        s.scTick = s.stepTicks;
                        s.cooldown = s.cfg.actionDelayTicks;
                        return SequenceRunner.StepResult.WAIT;
                    }
                }
            }
        }
    }

    static SequenceRunner.StepResult distribute(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            s.failReason = "no GUI open";
            return SequenceRunner.StepResult.FAIL;
        } else {
            int var3 = Math.max(1, var2.unit);
            int var4 = var2.count > 0 ? var2.count : 64 / var3 * var3;
            switch (s.distPhase) {
                case 0:
                    if (!InventoryHelper.carried(var1).isEmpty()) {
                        int var9 = s.distSource >= 0 ? s.distSource : InventoryHelper.findPlayerSlotInMenu(var1, var2.value);
                        if (var9 < 0) {
                            var9 = firstEmptyPlayerSlot(var1);
                        }

                        InventoryHelper.click(var1, var9, 0, ContainerInput.PICKUP);
                        paceClick(s);
                        return SequenceRunner.StepResult.WAIT;
                    }

                    int var5 = Integer.MAX_VALUE;

                    for (int var7 : var2.slots) {
                        ItemStack var8 = InventoryHelper.slotItem(var1, var7);
                        if (!var8.isEmpty() && !InventoryHelper.matches(var8, var2.value)) {
                            s.failReason = "slot " + var7 + " has something else in it";
                            return SequenceRunner.StepResult.FAIL;
                        }

                        var5 = Math.min(var5, var8.getCount());
                    }

                    int var10 = InventoryHelper.count(var1.player, var2.value);
                    int var11 = InventoryHelper.findPlayerSlotInMenu(var1, var2.value);
                    if (var5 >= var4 || var11 < 0 || var10 < var2.slots.size()) {
                        if (var5 >= var3) {
                            return SequenceRunner.StepResult.NEXT;
                        }

                        s.failReason = "not enough \"" + var2.value + "\" (need " + var3 * var2.slots.size() + ")";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    if (s.distRounds > 40) {
                        return var5 >= var3 ? SequenceRunner.StepResult.NEXT : SequenceRunner.StepResult.FAIL;
                    }

                    s.distSource = var11;
                    InventoryHelper.click(var1, var11, 0, ContainerInput.PICKUP);
                    s.distPhase = 1;
                    paceClick(s);
                    break;
                case 1:
                    InventoryHelper.click(var1, -999, quickcraft(0, 0), ContainerInput.QUICK_CRAFT);
                    s.distPhase = 2;
                    s.distIdx = 0;
                    paceClick(s);
                    break;
                case 2:
                    InventoryHelper.click(var1, var2.slots.get(s.distIdx), quickcraft(1, 0), ContainerInput.QUICK_CRAFT);
                    if (++s.distIdx >= var2.slots.size()) {
                        s.distPhase = 3;
                    }

                    paceClick(s);
                    break;
                case 3:
                    InventoryHelper.click(var1, -999, quickcraft(2, 0), ContainerInput.QUICK_CRAFT);
                    s.distPhase = 0;
                    s.distRounds++;
                    s.cooldown = s.cfg.actionDelayTicks + s.cfg.jitter();
                    break;
                default:
                    s.distPhase = 0;
            }

            return SequenceRunner.StepResult.WAIT;
        }
    }

    static int quickcraft(int var0, int var1) {
        return var0 & 3 | (var1 & 3) << 2;
    }

    static int firstEmptyPlayerSlot(Minecraft var0) {
        AbstractContainerScreen var1 = InventoryHelper.containerScreen(var0);
        if (var1 == null) {
            return -999;
        } else {
            for (int var2 = 0; var2 < var1.getMenu().slots.size(); var2++) {
                Slot var3 = var1.getMenu().slots.get(var2);
                if (var3.container instanceof Inventory && var3.getItem().isEmpty()) {
                    return var2;
                }
            }

            return -999;
        }
    }

    static SequenceRunner.StepResult clearSlots(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            return SequenceRunner.StepResult.NEXT;
        } else {
            for (int var4 : var2.slots) {
                if (!InventoryHelper.slotItem(var1, var4).isEmpty()) {
                    if (++s.repeatsDone > var2.slots.size() * 4) {
                        return SequenceRunner.StepResult.NEXT;
                    }

                    InventoryHelper.click(var1, var4, 0, ContainerInput.QUICK_MOVE);
                    s.cooldown = s.cfg.actionDelayTicks + s.cfg.jitter();
                    return SequenceRunner.StepResult.WAIT;
                }
            }

            return SequenceRunner.StepResult.NEXT;
        }
    }

    static SequenceRunner.StepResult takeOutput(SequenceRunner s, Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            s.failReason = "no GUI open";
            return SequenceRunner.StepResult.FAIL;
        } else {
            int var3 = Integer.parseInt(var2.value.trim());
            if (InventoryHelper.slotItem(var1, var3).isEmpty()) {
                if (s.repeatsDone > 0) {
                    return SequenceRunner.StepResult.NEXT;
                } else if (s.stepTicks > s.cfg.guiTimeoutTicks / 2) {
                    s.failReason = "nothing to craft in slot " + var3 + " (wrong recipe or slots?)";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else if (s.repeatsDone >= 64) {
                return SequenceRunner.StepResult.NEXT;
            } else {
                InventoryHelper.click(var1, var3, 0, ContainerInput.QUICK_MOVE);
                s.repeatsDone++;
                s.cooldown = s.cfg.actionDelayTicks + s.cfg.jitter();
                return SequenceRunner.StepResult.WAIT;
            }
        }
    }
}
