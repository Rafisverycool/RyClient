package com.ryclient.core.inventory;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.MacroConfig;
import com.ryclient.fish.player.PlayerActions;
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

/** Plays a list of menu steps (click this, type that, wait for this screen). */
public class SequenceRunner {
    final String label;
    final List<MacroConfig.Step> steps;
    final MacroConfig cfg;
    int index = 0;
    int useStage;
    int useBefore;
    int stepTicks = 0;
    int repeatsDone = 0;
    int cooldown = 0;
    final Map<Integer, Integer> sellTries = new HashMap<>();
    int placeSlotIdx = 0;
    int placedInSlot = 0;
    int pickedFrom = -1;
    int placeCount = -1;
    String failReason = "";
    final Map<String, Boolean> checks = new HashMap<>();
    final Map<String, String> vars = new HashMap<>();
    String resolvedAmount = null;
    double clickAccumulator = 0.0;
    int lastWatchCount = -1;
    int noGainClicks = 0;
    int gained = 0;
    int amountToCraft = 0;
    int scPhase = 0;
    int scTick = 0;
    int leftClicks = 0;
    int countBefore = 0;
    int capPhase = 0;
    double customPrice = 0.0;
    int distPhase = 0;
    int distIdx = 0;
    int distSource = -1;
    int distRounds = 0;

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
                RyClient.LOGGER.error("Step crashed", var5);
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

    void advance() {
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

    SequenceRunner.StepResult runStep(Minecraft var1, MacroConfig.Step var2) {
        String var3 = var2.type == null ? "" : var2.type.toLowerCase(Locale.ROOT);
        switch (var3) {
            case "command":
                String var23 = StepLookup.resolve(this, var1, var2.value);
                if (var23 == null) {
                    return SequenceRunner.StepResult.FAIL;
                }

                String var30 = var23.startsWith("/") ? var23.substring(1) : var23;
                if (var30.trim().equalsIgnoreCase("bz") || var30.trim().equalsIgnoreCase("bazaar")) {
                    // opens it with /bz, or walks to the Bazaar NPC when there is no Booster Cookie
                    return BazaarAccess.step(this, var1, this.stepTicks);
                }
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
                String var22 = StepLookup.resolve(this, var1, var2.value);
                int var29 = StepLookup.findSlot(this, var1, var22, var2);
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
                return InventoryMoves.place(this, var1, var2);
            case "checkitem":
                this.checks.put(var2.value, InventoryHelper.findContainerSlot(var1, StepLookup.resolve(this, var1, var2.value)) >= 0);
                return SequenceRunner.StepResult.NEXT;
            case "takeoutput":
                return InventoryMoves.takeOutput(this, var1, var2);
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
                    String var20 = StepLookup.resolve(this, var1, var2.value);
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
                String var19 = StepLookup.resolve(this, var1, var2.value);
                int var28 = StepLookup.findSlot(this, var1, var19, var2);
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
                String var18 = StepLookup.resolve(this, var1, var2.value);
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
                return BazaarSteps.openProduct(this, var1, var2);
            case "shiftclickuntilnogain":
                return InventoryMoves.shiftClickUntilNoGain(this, var1, var2);
            case "distribute":
                return InventoryMoves.distribute(this, var1, var2);
            case "clearslots":
                return InventoryMoves.clearSlots(this, var1, var2);
            case "usehotbar":
                String var17 = StepLookup.resolve(this, var1, var2.value).toLowerCase(Locale.ROOT);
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

                    for (String var42 : StepLookup.resolve(this, var1, var2.value).split(",")) {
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
                                            RyClient.LOGGER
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

                    for (String var10 : StepLookup.resolve(this, var1, var2.value).split("\\|")) {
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
                return BazaarSteps.buyPriceCapped(this, var1, var2);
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

    SequenceRunner.StepResult repeatOrNext(MacroConfig.Step var1) {
        this.repeatsDone++;
        if (this.repeatsDone >= Math.max(1, var1.count)) {
            return SequenceRunner.StepResult.NEXT;
        } else {
            this.cooldown = this.cfg.actionDelayTicks + this.cfg.jitter();
            return SequenceRunner.StepResult.WAIT;
        }
    }

    public int gained() {
        return this.gained;
    }

    public static enum Result {
        RUNNING,
        DONE,
        FAILED;
    }

    static enum StepResult {
        NEXT,
        WAIT,
        FAIL;
    }

    // ---- moved out; kept here so other files can still call them ----
    public SequenceRunner var(String var1, String var2) {
        return StepLookup.var(this, var1, var2);
    }
}
