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


import com.altarmacro.fish.player.PlayerActions;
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

public class SequenceRunner {
    private final String label;
    private final List<MacroConfig.Step> steps;
    private final MacroConfig cfg;
    private int index = 0;
    private int useStage;
    private int useBefore;
    private int stepTicks = 0;
    private int repeatsDone = 0;
    private int cooldown = 0;
    private final Map<Integer, Integer> sellTries = new HashMap<>();
    private int placeSlotIdx = 0;
    private int placedInSlot = 0;
    private int pickedFrom = -1;
    private int placeCount = -1;
    private String failReason = "";
    private final Map<String, Boolean> checks = new HashMap<>();
    private final Map<String, String> vars = new HashMap<>();
    private String resolvedAmount = null;
    private double clickAccumulator = 0.0;
    private int lastWatchCount = -1;
    private int noGainClicks = 0;
    private int gained = 0;
    private int amountToCraft = 0;
    private int scPhase = 0;
    private int scTick = 0;
    private int leftClicks = 0;
    private int countBefore = 0;
    private int capPhase = 0;
    private double customPrice = 0.0;
    private int distPhase = 0;
    private int distIdx = 0;
    private int distSource = -1;
    private int distRounds = 0;

    public void restart() {
        this.index = -1;
        this.advance();
        this.cooldown = 0;
        this.resolvedAmount = null;
    }

    public SequenceRunner(String var1, List<MacroConfig.Step> var2, MacroConfig var3) {
        this.label = var1;
        this.steps = var2;
        this.cfg = var3;
    }

    public String failReason() {
        return this.label + " step " + (this.index + 1) + ": " + this.failReason;
    }

    public SequenceRunner.Result tick(Minecraft var1) {
        if (this.index >= this.steps.size()) {
            return SequenceRunner.Result.DONE;
        } else if (this.cooldown > 0) {
            this.cooldown--;
            return SequenceRunner.Result.RUNNING;
        } else {
            MacroConfig.Step var2 = this.steps.get(this.index);
            this.stepTicks++;

            SequenceRunner.StepResult var3;
            try {
                var3 = this.runStep(var1, var2);
            } catch (Exception var5) {
                AltarMacroClient.LOGGER.error("Step crashed", var5);
                this.failReason = var5.toString();
                var3 = SequenceRunner.StepResult.FAIL;
            }

            switch (var3) {
                case NEXT:
                    this.advance();
                case WAIT:
                default:
                    break;
                case FAIL:
                    if (!var2.optional) {
                        return SequenceRunner.Result.FAILED;
                    }

                    this.advance();
            }

            return this.index >= this.steps.size() ? SequenceRunner.Result.DONE : SequenceRunner.Result.RUNNING;
        }
    }

    private void advance() {
        this.index++;
        this.stepTicks = 0;
        this.repeatsDone = 0;
        this.placeSlotIdx = 0;
        this.placedInSlot = 0;
        this.pickedFrom = -1;
        this.placeCount = -1;
        this.distPhase = 0;
        this.distIdx = 0;
        this.distSource = -1;
        this.distRounds = 0;
        this.lastWatchCount = -1;
        this.noGainClicks = 0;
        this.scPhase = 0;
        this.capPhase = 0;
        this.scTick = 0;
        this.leftClicks = 0;
        if (!"shiftclickuntilnogain".equalsIgnoreCase(this.steps.get(Math.max(0, this.index - 1)).type)) {
            this.gained = 0;
        }

        this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
    }

    private SequenceRunner.StepResult runStep(Minecraft var1, MacroConfig.Step var2) {
        String var3 = var2.type == null ? "" : var2.type.toLowerCase(Locale.ROOT);
        switch (var3) {
            case "command":
                String var23 = this.resolve(var1, var2.value);
                if (var23 == null) {
                    return SequenceRunner.StepResult.FAIL;
                }

                String var30 = var23.startsWith("/") ? var23.substring(1) : var23;
                var1.player.connection.sendCommand(var30);
                return SequenceRunner.StepResult.NEXT;
            case "waitscreen":
                if (InventoryHelper.screenTitleContains(var1, var2.value)) {
                    return SequenceRunner.StepResult.NEXT;
                } else {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks) {
                        this.failReason = "GUI \"" + var2.value + "\" never opened";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                }
            case "clickitem":
            case "shiftclickitem":
                String var22 = this.resolve(var1, var2.value);
                int var29 = this.findSlot(var1, var22, var2);
                if (var29 < 0) {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks / 2) {
                        this.failReason = "no item \"" + var22 + "\" in GUI";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                }

                ContainerInput var35 = var3.startsWith("shift") ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP;
                InventoryHelper.click(var1, var29, 0, var35);
                return this.repeatOrNext(var2);
            case "clickslot":
            case "shiftclickslot":
                if (InventoryHelper.containerScreen(var1) == null) {
                    this.failReason = "no GUI open";
                    return SequenceRunner.StepResult.FAIL;
                }

                ContainerInput var21 = var3.startsWith("shift") ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP;
                InventoryHelper.click(var1, Integer.parseInt(var2.value.trim()), 0, var21);
                return this.repeatOrNext(var2);
            case "place":
                return this.place(var1, var2);
            case "checkitem":
                this.checks.put(var2.value, InventoryHelper.findContainerSlot(var1, this.resolve(var1, var2.value)) >= 0);
                return SequenceRunner.StepResult.NEXT;
            case "takeoutput":
                return this.takeOutput(var1, var2);
            case "waitsign":
                if (SignHelper.isOpen(var1)) {
                    return SequenceRunner.StepResult.NEXT;
                } else {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks) {
                        this.failReason = "sign input never opened";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                }
            case "signinput":
                if (!SignHelper.isOpen(var1)) {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks) {
                        this.failReason = "sign input never opened";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                } else {
                    String var20 = this.resolve(var1, var2.value);
                    if (var20 == null) {
                        return SequenceRunner.StepResult.FAIL;
                    } else {
                        if (!SignHelper.submit(var1, var20)) {
                            this.failReason = "couldn't write \"" + var20 + "\" on the sign";
                            return SequenceRunner.StepResult.FAIL;
                        }

                        return SequenceRunner.StepResult.NEXT;
                    }
                }
            case "rightclickitem":
                String var19 = this.resolve(var1, var2.value);
                int var28 = this.findSlot(var1, var19, var2);
                if (var28 < 0) {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks / 2) {
                        this.failReason = "no item \"" + var19 + "\" in GUI";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                }

                InventoryHelper.click(var1, var28, 1, ContainerInput.PICKUP);
                return this.repeatOrNext(var2);
            case "clicktext":
                String var18 = this.resolve(var1, var2.value);
                int var27 = InventoryHelper.findContainerSlotByText(var1, var18);
                if (var27 < 0) {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks / 2) {
                        this.failReason = "nothing mentioning \"" + var18 + "\" in GUI";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                }

                InventoryHelper.click(var1, var27, 0, ContainerInput.PICKUP);
                return this.repeatOrNext(var2);
            case "openproduct":
                return this.openProduct(var1, var2);
            case "shiftclickuntilnogain":
                return this.shiftClickUntilNoGain(var1, var2);
            case "distribute":
                return this.distribute(var1, var2);
            case "clearslots":
                return this.clearSlots(var1, var2);
            case "usehotbar":
                String var17 = this.resolve(var1, var2.value).toLowerCase(Locale.ROOT);
                Inventory var26 = var1.player.getInventory();
                int var34 = -1;

                for (int var39 = 0; var39 < 9; var39++) {
                    if (InventoryHelper.name(var26.getItem(var39)).toLowerCase(Locale.ROOT).contains(var17)) {
                        var34 = var39;
                        break;
                    }
                }

                if (var34 < 0) {
                    this.failReason = "no \"" + var2.value + "\" in your hotbar";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    if (this.useStage == 0) {
                        if (var1.gui.screen() != null) {
                            if (this.stepTicks <= this.cfg.guiTimeoutTicks) {
                                return SequenceRunner.StepResult.WAIT;
                            }

                            this.failReason = "a menu stayed open";
                            return SequenceRunner.StepResult.FAIL;
                        }

                        this.useBefore = var26.getSelectedSlot();
                        var26.setSelectedSlot(var34);
                    } else if (this.useStage == 2) {
                        PlayerActions.useHeldItem(var1, var1.player);
                    }

                    if (++this.useStage < 6) {
                        return SequenceRunner.StepResult.WAIT;
                    } else {
                        this.useStage = 0;
                        var26.setSelectedSlot(this.useBefore);
                        return SequenceRunner.StepResult.NEXT;
                    }
                }
            case "waitscreennot":
                if (InventoryHelper.containerScreen(var1) != null && !InventoryHelper.screenTitleContains(var1, var2.value)) {
                    return SequenceRunner.StepResult.NEXT;
                } else {
                    if (this.stepTicks > this.cfg.guiTimeoutTicks) {
                        this.failReason = "\"" + var2.value + "\" never changed to the next menu";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    return SequenceRunner.StepResult.WAIT;
                }
            case "sellslots":
                if (InventoryHelper.containerScreen(var1) == null) {
                    this.failReason = "no shop open";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    HashSet var16 = new HashSet();
                    String var25 = this.vars.getOrDefault("$SELL_LIST", "");

                    for (String var11 : var25.split("[|]")) {
                        if (!var11.isBlank()) {
                            var16.add(var11.trim().toLowerCase(Locale.ROOT));
                        }
                    }

                    for (String var42 : this.resolve(var1, var2.value).split(",")) {
                        if (!var42.isBlank()) {
                            int var12 = Integer.parseInt(var42.trim());
                            int var13 = InventoryHelper.menuSlotForInventory(var1, var12);
                            if (var13 >= 0) {
                                ItemStack var14 = InventoryHelper.slotItem(var1, var13);
                                if (!var14.isEmpty() && (var16.isEmpty() || var16.contains(InventoryHelper.name(var14).toLowerCase(Locale.ROOT)))) {
                                    int var15 = this.sellTries.merge(var13, 1, Integer::sum);
                                    if (var15 <= 4) {
                                        if (!InventoryHelper.carried(var1).isEmpty()) {
                                            InventoryHelper.click(var1, var13, 0, ContainerInput.PICKUP);
                                        }

                                        InventoryHelper.click(var1, var13, 0, var15 <= 2 ? ContainerInput.PICKUP : ContainerInput.QUICK_MOVE);
                                        if (var15 == 1) {
                                            AltarMacroClient.LOGGER
                                                .info("NPC sell: clicked {} in menu slot {} (inv {})", new Object[]{InventoryHelper.name(var14), var13, var12});
                                        }

                                        this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter() + 2;
                                        return SequenceRunner.StepResult.WAIT;
                                    }

                                    if (var15 == 5) {
                                        AltarMacro.say(var1, ChatFormatting.YELLOW, "The shop won't take " + InventoryHelper.name(var14) + ", leaving it.");
                                    }
                                }
                            }
                        }
                    }

                    this.sellTries.clear();
                    return SequenceRunner.StepResult.NEXT;
                }
            case "sellinventory":
                if (InventoryHelper.containerScreen(var1) == null) {
                    this.failReason = "no shop open";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    HashSet var6 = new HashSet();

                    for (String var10 : this.resolve(var1, var2.value).split("\\|")) {
                        if (!var10.isBlank()) {
                            var6.add(var10.trim().toLowerCase(Locale.ROOT));
                        }
                    }

                    AbstractContainerMenu var24 = InventoryHelper.containerScreen(var1).getMenu();

                    for (int var31 = 0; var31 < var24.slots.size(); var31++) {
                        Slot var36 = var24.slots.get(var31);
                        if (var36.container instanceof Inventory
                            && !var36.getItem().isEmpty()
                            && var6.contains(InventoryHelper.name(var36.getItem()).toLowerCase(Locale.ROOT))
                            && this.sellTries.merge(var31, 1, Integer::sum) <= 3) {
                            InventoryHelper.click(var1, var31, 0, ContainerInput.PICKUP);
                            this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
                            return SequenceRunner.StepResult.WAIT;
                        }
                    }

                    this.sellTries.clear();
                    return SequenceRunner.StepResult.NEXT;
                }
            case "buypricecapped":
                return this.buyPriceCapped(var1, var2);
            case "closescreen":
                if (var1.gui.screen() != null) {
                    var1.player.closeContainer();
                }

                return SequenceRunner.StepResult.NEXT;
            case "wait":
                return this.stepTicks >= Integer.parseInt(var2.value.trim()) ? SequenceRunner.StepResult.NEXT : SequenceRunner.StepResult.WAIT;
            default:
                this.failReason = "unknown step type \"" + var2.type + "\"";
                return SequenceRunner.StepResult.FAIL;
        }
    }

    public boolean checked(String var1) {
        return this.checks.getOrDefault(var1, false);
    }

    public SequenceRunner var(String var1, String var2) {
        this.vars.put(var1, var2);
        return this;
    }

    private String resolve(Minecraft var1, String var2) {
        if (var2 == null) {
            return null;
        } else if ("$ORDER".equals(var2)) {
            return "BUY " + this.cfg.craftIngredient;
        } else if ("$FLIP_PRICE".equals(var2)) {
            String var9 = this.vars.getOrDefault("$BAZAAR_ID", "");
            PriceService.Price var10 = PriceService.get(var9);
            if (var10 != null && !(var10.buy() <= 0.0)) {
                double var12 = Math.ceil(var10.buy() * (1.0 + this.cfg.craft.flipMarkup) * 10.0) / 10.0;
                String var7 = String.format(Locale.ROOT, "%.1f", var12);
                AltarMacro.say(
                    var1,
                    ChatFormatting.GRAY,
                    "Flip price " + var7 + " (lowest sell offer " + var10.buy() + " +" + Math.round(this.cfg.craft.flipMarkup * 100.0) + "%)"
                );
                return var7;
            } else {
                this.failReason = "no Cofl price for " + var9 + " yet";
                return null;
            }
        } else if (var2.contains("$") && (this.vars.containsKey("$AMOUNT") || !"$AMOUNT".equals(var2))) {
            String var8 = var2;
            ArrayList<String> var4 = new ArrayList<>(this.vars.keySet());
            var4.sort((var0, var1x) -> var1x.length() - var0.length());

            for (String var6 : var4) {
                var8 = var8.replace(var6, this.vars.get(var6));
            }

            return var8;
        } else if (!"$AMOUNT".equals(var2)) {
            return var2;
        } else {
            if (this.resolvedAmount == null) {
                long var3 = Purse.read(var1);
                boolean var5 = var3 >= this.cfg.bigOrderPurse;
                this.resolvedAmount = var5 ? this.cfg.bigOrderButton : this.cfg.smallOrderButton;
                AltarMacro.say(var1, ChatFormatting.GRAY, "Purse " + (var3 < 0L ? "unknown" : DragonCalc.coins(var3)) + " -> \"" + this.resolvedAmount + "\"");
            }

            return this.resolvedAmount;
        }
    }

    private int findSlot(Minecraft var1, String var2, MacroConfig.Step var3) {
        if (var3.lore != null && !var3.lore.isBlank()) {
            int var4 = this.findByNameAndLore(var1, var2, this.resolve(var1, var3.lore));
            if (var4 >= 0 || this.stepTicks <= 30) {
                return var4;
            }
        }

        int var5 = InventoryHelper.findContainerSlot(var1, var2);
        if (var5 < 0 && this.stepTicks > 10) {
            var5 = InventoryHelper.findContainerSlotByText(var1, var2);
        }

        return var5;
    }

    private int findByNameAndLore(Minecraft var1, String var2, String var3) {
        AbstractContainerScreen var4 = InventoryHelper.containerScreen(var1);
        if (var4 == null) {
            return -1;
        } else {
            String var5 = var2.toLowerCase(Locale.ROOT);
            String var6 = var3.toLowerCase(Locale.ROOT);
            int var7 = -1;

            for (int var8 = 0; var8 < var4.getMenu().slots.size(); var8++) {
                Slot var9 = var4.getMenu().slots.get(var8);
                if (!(var9.container instanceof Inventory)
                    && !var9.getItem().isEmpty()
                    && InventoryHelper.name(var9.getItem()).toLowerCase(Locale.ROOT).contains(var5)) {
                    List<String> var10 = InventoryHelper.lore(var9.getItem());
                    boolean var11 = false;
                    boolean var12 = false;

                    for (String var14 : var10) {
                        String var15 = var14.toLowerCase(Locale.ROOT);
                        if (var15.contains(var6)) {
                            var11 = true;
                        }

                        if (var15.contains("100%")) {
                            var12 = true;
                        }
                    }

                    if (var11) {
                        if (var12) {
                            return var8;
                        }

                        if (var7 < 0) {
                            var7 = var8;
                        }
                    }
                }
            }

            return var7;
        }
    }

    private SequenceRunner.StepResult repeatOrNext(MacroConfig.Step var1) {
        this.repeatsDone++;
        if (this.repeatsDone >= Math.max(1, var1.count)) {
            return SequenceRunner.StepResult.NEXT;
        } else {
            this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
            return SequenceRunner.StepResult.WAIT;
        }
    }

    private SequenceRunner.StepResult place(Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            this.failReason = "no GUI open";
            return SequenceRunner.StepResult.FAIL;
        } else {
            if (this.placeCount < 0) {
                if (var2.count > 0) {
                    this.placeCount = var2.count;
                } else {
                    int var3 = Math.max(1, var2.unit);
                    int var4 = InventoryHelper.count(var1.player, var2.value);
                    int var5 = Math.min(var4 / Math.max(1, var2.slots.size()), 64);
                    this.placeCount = var5 / var3 * var3;
                    if (this.placeCount <= 0) {
                        this.failReason = "not enough \"" + var2.value + "\" (have " + var4 + ", need " + var3 * var2.slots.size() + ")";
                        return SequenceRunner.StepResult.FAIL;
                    }
                }
            }

            if (this.placeSlotIdx >= var2.slots.size()) {
                if (!InventoryHelper.carried(var1).isEmpty() && this.pickedFrom >= 0) {
                    InventoryHelper.click(var1, this.pickedFrom, 0, ContainerInput.PICKUP);
                }

                return SequenceRunner.StepResult.NEXT;
            } else {
                if (InventoryHelper.carried(var1).isEmpty()) {
                    int var6 = InventoryHelper.findPlayerSlotInMenu(var1, var2.value);
                    if (var6 < 0) {
                        this.failReason = "ran out of \"" + var2.value + "\" while placing";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    this.pickedFrom = var6;
                    InventoryHelper.click(var1, var6, 0, ContainerInput.PICKUP);
                } else {
                    InventoryHelper.click(var1, var2.slots.get(this.placeSlotIdx), 1, ContainerInput.PICKUP);
                    this.placedInSlot++;
                    if (this.placedInSlot >= this.placeCount) {
                        this.placedInSlot = 0;
                        this.placeSlotIdx++;
                    }
                }

                this.paceClick();
                return SequenceRunner.StepResult.WAIT;
            }
        }
    }

    private void paceClick() {
        double var1 = Math.max(1.0, Math.min(20.0, this.cfg.placeClicksPerSecond));
        double var3 = this.cfg.randomDelayTicks > 0 ? 0.75 + ThreadLocalRandom.current().nextDouble() * 0.5 : 1.0;
        this.clickAccumulator += 20.0 / var1 * var3;
        int var5 = (int)this.clickAccumulator;
        this.clickAccumulator -= var5;
        this.cooldown = Math.max(0, var5 - 1);
    }

    private SequenceRunner.StepResult openProduct(Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.findContainerSlot(var1, "Create Buy Order") >= 0) {
            return SequenceRunner.StepResult.NEXT;
        } else {
            String var3 = this.resolve(var1, var2.value);
            if (this.repeatsDone < 4 && this.stepTicks <= this.cfg.guiTimeoutTicks * 2) {
                int var4 = InventoryHelper.findExactContainerSlot(var1, var3);
                if (var4 < 0) {
                    return SequenceRunner.StepResult.WAIT;
                } else {
                    InventoryHelper.click(var1, var4, 0, ContainerInput.PICKUP);
                    this.repeatsDone++;
                    this.cooldown = this.cfg.actionDelayTicks + 6 + this.cfg.jitter();
                    return SequenceRunner.StepResult.WAIT;
                }
            } else {
                this.failReason = "couldn't open the bazaar page for \"" + var3 + "\"";
                return SequenceRunner.StepResult.FAIL;
            }
        }
    }

    private SequenceRunner.StepResult buyPriceCapped(Minecraft var1, MacroConfig.Step var2) {
        double var3 = 0.0;

        try {
            var3 = Double.parseDouble(this.vars.getOrDefault("$MAX_PRICE", "0").replace(",", ""));
        } catch (NumberFormatException var15) {
        }

        boolean var5 = "1".equals(this.vars.get("$MATCH_TOP"));
        if (this.capPhase == 1) {
            if (!SignHelper.isOpen(var1)) {
                if (this.stepTicks > this.cfg.guiTimeoutTicks) {
                    this.failReason = "the custom price sign never opened";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else {
                double var16 = Math.round(this.customPrice * 10.0) / 10.0;
                SignHelper.submit(var1, var16 == Math.floor(var16) ? String.valueOf((long)var16) : String.format(Locale.ROOT, "%.1f", var16));
                this.capPhase = 0;
                return SequenceRunner.StepResult.NEXT;
            }
        } else {
            String var6 = this.resolve(var1, var2.value);
            int var7 = this.findSlot(var1, var6, var2);
            if (var7 < 0) {
                if (this.stepTicks > this.cfg.guiTimeoutTicks / 2) {
                    this.failReason = "no item \"" + var6 + "\" in GUI";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else {
                int var8 = var5 ? InventoryHelper.findContainerSlot(var1, "Same as Top Order") : -1;
                int var9 = var8 >= 0 ? var8 : var7;
                double var10 = unitPrice(var1, var9);
                boolean var12 = false;
                if (var5 && var8 < 0) {
                    if (var10 < 0.0) {
                        InventoryHelper.click(var1, var7, 0, ContainerInput.PICKUP);
                        return SequenceRunner.StepResult.NEXT;
                    }

                    var10 -= 0.1;
                    var12 = true;
                }

                if (var3 > 0.0 && (var10 < 0.0 || var10 > var3)) {
                    AltarMacro.say(
                        var1,
                        ChatFormatting.YELLOW,
                        (var10 < 0.0 ? "Couldn't read the top order price" : "Top order price is " + DragonCalc.coins(var10))
                            + ", ordering at your max "
                            + DragonCalc.coins(var3)
                            + " instead."
                    );
                    var10 = var3;
                    var12 = true;
                }

                if (!var12) {
                    for (String var14 : InventoryHelper.lore(InventoryHelper.slotItem(var1, var9))) {
                        if (var14.toLowerCase(Locale.ROOT).contains("afford")) {
                            this.failReason = "CANT_AFFORD:" + (var10 < 0.0 ? 0.0 : var10);
                            return SequenceRunner.StepResult.FAIL;
                        }
                    }

                    InventoryHelper.click(var1, var9, 0, ContainerInput.PICKUP);
                    return SequenceRunner.StepResult.NEXT;
                } else {
                    int var13 = InventoryHelper.findContainerSlot(var1, "Custom Price");
                    if (var13 < 0) {
                        this.failReason = "no \"Custom Price\" button";
                        return SequenceRunner.StepResult.FAIL;
                    } else {
                        this.customPrice = var10;
                        InventoryHelper.click(var1, var13, 0, ContainerInput.PICKUP);
                        this.capPhase = 1;
                        return SequenceRunner.StepResult.WAIT;
                    }
                }
            }
        }
    }

    private static double unitPrice(Minecraft var0, int var1) {
        Pattern var2 = Pattern.compile("([0-9,]+(?:[.][0-9]+)?)[ ]*coins");

        for (String var4 : InventoryHelper.lore(InventoryHelper.slotItem(var0, var1))) {
            if (var4.toLowerCase(Locale.ROOT).contains("unit")) {
                Matcher var5 = var2.matcher(var4);
                if (var5.find()) {
                    return Double.parseDouble(var5.group(1).replace(",", ""));
                }
            }
        }

        return -1.0;
    }

    public int gained() {
        return this.gained;
    }

    private SequenceRunner.StepResult shiftClickUntilNoGain(Minecraft var1, MacroConfig.Step var2) {
        String var3 = this.resolve(var1, var2.watch != null && !var2.watch.isBlank() ? var2.watch : var2.value);
        int var4 = var1.player == null ? 0 : InventoryHelper.count(var1.player, var3);
        if (this.scPhase == 1) {
            if (SignHelper.isOpen(var1)) {
                SignHelper.submit(var1, String.valueOf(this.amountToCraft));
                this.scPhase = 2;
                this.scTick = this.stepTicks;
                this.leftClicks = 0;
                this.cooldown = this.cfg.actionDelayTicks + 6;
                return SequenceRunner.StepResult.WAIT;
            } else if (this.stepTicks - this.scTick > this.cfg.guiTimeoutTicks) {
                this.failReason = "the Supercraft amount sign never opened";
                return SequenceRunner.StepResult.FAIL;
            } else {
                return SequenceRunner.StepResult.WAIT;
            }
        } else if (InventoryHelper.containerScreen(var1) == null) {
            if (this.scPhase == 0 && this.gained > 0) {
                return SequenceRunner.StepResult.NEXT;
            } else if (this.stepTicks - this.scTick <= this.cfg.guiTimeoutTicks) {
                return SequenceRunner.StepResult.WAIT;
            } else {
                this.failReason = this.scPhase == 0 ? "the recipe menu never opened" : "the recipe menu didn't come back after the sign";
                return SequenceRunner.StepResult.FAIL;
            }
        } else {
            int var5 = InventoryHelper.findContainerSlotByText(var1, this.resolve(var1, var2.value));
            if (var5 < 0) {
                if (this.stepTicks - this.scTick > this.cfg.guiTimeoutTicks / 2) {
                    this.failReason = "no \"" + var2.value + "\" button (name or lore)";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else if (this.scPhase == 2) {
                InventoryHelper.click(var1, var5, 0, ContainerInput.PICKUP);
                this.leftClicks++;
                this.countBefore = var4;
                this.scPhase = 3;
                this.scTick = this.stepTicks;
                this.cooldown = this.cfg.actionDelayTicks + 6 + this.cfg.jitter();
                return SequenceRunner.StepResult.WAIT;
            } else if (this.scPhase == 3) {
                if (var4 > this.countBefore) {
                    this.gained = this.gained + (var4 - this.countBefore);
                    this.scPhase = 0;
                    this.scTick = this.stepTicks;
                    AltarMacro.say(var1, ChatFormatting.GRAY, "Supercrafted " + (var4 - this.countBefore) + "x " + var3 + ".");
                    this.cooldown = this.cfg.actionDelayTicks + 4;
                    return SequenceRunner.StepResult.WAIT;
                } else if (this.stepTicks - this.scTick < 20) {
                    return SequenceRunner.StepResult.WAIT;
                } else if (this.leftClicks < 2) {
                    this.scPhase = 2;
                    return SequenceRunner.StepResult.WAIT;
                } else {
                    this.scPhase = 0;
                    if (this.gained > 0) {
                        return SequenceRunner.StepResult.NEXT;
                    } else {
                        this.failReason = "clicked the Supercraft pickaxe twice and nothing was crafted";
                        return SequenceRunner.StepResult.FAIL;
                    }
                }
            } else {
                ItemStack var6 = InventoryHelper.slotItem(var1, var5);
                List<String> var7 = InventoryHelper.lore(var6);
                if (var7.stream().anyMatch(var0 -> var0.toLowerCase(Locale.ROOT).contains("missing ingredients"))) {
                    if (this.gained > 0) {
                        AltarMacro.say(var1, ChatFormatting.GRAY, "Crafted " + this.gained + "x " + var3 + ".");
                        return SequenceRunner.StepResult.NEXT;
                    } else {
                        StringBuilder var22 = new StringBuilder();

                        for (String var24 : var7) {
                            if (var24.matches(".*\\d[\\d,]*/\\d[\\d,]*.*") && !var24.contains("✔")) {
                                String var11 = var24.replaceAll("^[^0-9]*", "").trim();
                                var22.append(var22.isEmpty() ? "" : ", ").append(var11);
                            }
                        }

                        this.failReason = "missing ingredients" + (var22.isEmpty() ? "" : ": " + var22);
                        AltarMacro.say(var1, ChatFormatting.RED, "Supercraft: " + this.failReason);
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
                    if (var10 <= 0L || this.repeatsDone > 40) {
                        AltarMacro.say(var1, ChatFormatting.GRAY, "Crafted " + this.gained + "x " + var3 + ".");
                        return SequenceRunner.StepResult.NEXT;
                    } else if (var26 <= 0) {
                        this.failReason = "NO_SPACE:" + var10;
                        return SequenceRunner.StepResult.FAIL;
                    } else {
                        this.repeatsDone++;
                        this.amountToCraft = var26;
                        AltarMacro.say(
                            var1, ChatFormatting.GRAY, "Supercrafting " + var26 + "x " + var3 + " (materials for " + var10 + ", room for " + var25 * 64 + ")"
                        );
                        InventoryHelper.click(var1, var5, 1, ContainerInput.PICKUP);
                        this.scPhase = 1;
                        this.scTick = this.stepTicks;
                        this.cooldown = this.cfg.actionDelayTicks;
                        return SequenceRunner.StepResult.WAIT;
                    }
                }
            }
        }
    }

    private SequenceRunner.StepResult distribute(Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            this.failReason = "no GUI open";
            return SequenceRunner.StepResult.FAIL;
        } else {
            int var3 = Math.max(1, var2.unit);
            int var4 = var2.count > 0 ? var2.count : 64 / var3 * var3;
            switch (this.distPhase) {
                case 0:
                    if (!InventoryHelper.carried(var1).isEmpty()) {
                        int var9 = this.distSource >= 0 ? this.distSource : InventoryHelper.findPlayerSlotInMenu(var1, var2.value);
                        if (var9 < 0) {
                            var9 = firstEmptyPlayerSlot(var1);
                        }

                        InventoryHelper.click(var1, var9, 0, ContainerInput.PICKUP);
                        this.paceClick();
                        return SequenceRunner.StepResult.WAIT;
                    }

                    int var5 = Integer.MAX_VALUE;

                    for (int var7 : var2.slots) {
                        ItemStack var8 = InventoryHelper.slotItem(var1, var7);
                        if (!var8.isEmpty() && !InventoryHelper.matches(var8, var2.value)) {
                            this.failReason = "slot " + var7 + " has something else in it";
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

                        this.failReason = "not enough \"" + var2.value + "\" (need " + var3 * var2.slots.size() + ")";
                        return SequenceRunner.StepResult.FAIL;
                    }

                    if (this.distRounds > 40) {
                        return var5 >= var3 ? SequenceRunner.StepResult.NEXT : SequenceRunner.StepResult.FAIL;
                    }

                    this.distSource = var11;
                    InventoryHelper.click(var1, var11, 0, ContainerInput.PICKUP);
                    this.distPhase = 1;
                    this.paceClick();
                    break;
                case 1:
                    InventoryHelper.click(var1, -999, quickcraft(0, 0), ContainerInput.QUICK_CRAFT);
                    this.distPhase = 2;
                    this.distIdx = 0;
                    this.paceClick();
                    break;
                case 2:
                    InventoryHelper.click(var1, var2.slots.get(this.distIdx), quickcraft(1, 0), ContainerInput.QUICK_CRAFT);
                    if (++this.distIdx >= var2.slots.size()) {
                        this.distPhase = 3;
                    }

                    this.paceClick();
                    break;
                case 3:
                    InventoryHelper.click(var1, -999, quickcraft(2, 0), ContainerInput.QUICK_CRAFT);
                    this.distPhase = 0;
                    this.distRounds++;
                    this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
                    break;
                default:
                    this.distPhase = 0;
            }

            return SequenceRunner.StepResult.WAIT;
        }
    }

    private static int quickcraft(int var0, int var1) {
        return var0 & 3 | (var1 & 3) << 2;
    }

    private static int firstEmptyPlayerSlot(Minecraft var0) {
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

    private SequenceRunner.StepResult clearSlots(Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            return SequenceRunner.StepResult.NEXT;
        } else {
            for (int var4 : var2.slots) {
                if (!InventoryHelper.slotItem(var1, var4).isEmpty()) {
                    if (++this.repeatsDone > var2.slots.size() * 4) {
                        return SequenceRunner.StepResult.NEXT;
                    }

                    InventoryHelper.click(var1, var4, 0, ContainerInput.QUICK_MOVE);
                    this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
                    return SequenceRunner.StepResult.WAIT;
                }
            }

            return SequenceRunner.StepResult.NEXT;
        }
    }

    private SequenceRunner.StepResult takeOutput(Minecraft var1, MacroConfig.Step var2) {
        if (InventoryHelper.containerScreen(var1) == null) {
            this.failReason = "no GUI open";
            return SequenceRunner.StepResult.FAIL;
        } else {
            int var3 = Integer.parseInt(var2.value.trim());
            if (InventoryHelper.slotItem(var1, var3).isEmpty()) {
                if (this.repeatsDone > 0) {
                    return SequenceRunner.StepResult.NEXT;
                } else if (this.stepTicks > this.cfg.guiTimeoutTicks / 2) {
                    this.failReason = "nothing to craft in slot " + var3 + " (wrong recipe or slots?)";
                    return SequenceRunner.StepResult.FAIL;
                } else {
                    return SequenceRunner.StepResult.WAIT;
                }
            } else if (this.repeatsDone >= 64) {
                return SequenceRunner.StepResult.NEXT;
            } else {
                InventoryHelper.click(var1, var3, 0, ContainerInput.QUICK_MOVE);
                this.repeatsDone++;
                this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
                return SequenceRunner.StepResult.WAIT;
            }
        }
    }

    public static enum Result {
        RUNNING,
        DONE,
        FAILED;
    }

    private static enum StepResult {
        NEXT,
        WAIT,
        FAIL;
    }
}
