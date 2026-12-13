package com.altarmacro.altar.macro;

import com.altarmacro.altar.calc.*;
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


import com.altarmacro.fish.player.Rotator;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;

public class AltarMacro {
    private static final int MAX_INTERACT_RETRIES = 3;
    private static final int MAX_FAILED_DONATIONS = 3;
    private final ProfitTracker tracker = new ProfitTracker();
    private MacroConfig cfg;
    private AltarMacro.State state = AltarMacro.State.IDLE;
    private int stateTicks = 0;
    private int cooldown = 0;
    private HitResult altarTarget;
    private int altarEntityId = -1;
    private String currentItem;
    private int currentItemCountBefore;
    private Map<String, Integer> before;
    private int interactRetries = 0;
    private int failedDonations = 0;
    private SequenceRunner runner;
    private int craftsLeft = 0;
    private int failedRestocks = 0;
    private boolean ranFullInvSequence = false;
    private int donatedThisBatch = 0;
    private boolean checkedSinceEmpty = false;
    private MacroConfig.SellItem sellingItem;
    private final Set<String> sellFailed = new HashSet<>();
    private boolean orderFilled = false;
    private boolean ordersOutstanding = false;
    private double banked = 0.0;
    private boolean turning;
    private static final Pattern FILLED = Pattern.compile("Buy Order for ([\\d,]+)x (.+?) was filled");
    private boolean fetching = false;

    public AltarMacro(MacroConfig var1) {
        this.cfg = var1;
    }

    public String status() {
        return switch (this.state) {
            case IDLE -> this.orderFilled ? "Idle (order filled)" : "Idle";
            case CLAIM_ONLY, CLAIM -> "Claiming order";
            case SELL -> "Sell offer: " + (this.sellingItem == null ? "" : this.sellingItem.name);
            case PREP, INTERACT, WAIT_GUI, CONFIRM, SETTLE, NEXT_IN_GUI -> "Donating";
            case BUY -> "Placing buy order";
            case WAIT_ORDERS -> "Waiting for order to fill (" + this.stateTicks / 20 + "s)";
            case CRAFT -> "Crafting";
            case FULL_INV_SEQ -> "Clearing inventory";
        };
    }

    public MacroConfig config() {
        return this.cfg;
    }

    public boolean running() {
        return this.state != AltarMacro.State.IDLE;
    }

    public ProfitTracker tracker() {
        return this.tracker;
    }

    public void setConfig(MacroConfig var1) {
        this.cfg = var1;
    }

    public void toggle(Minecraft var1) {
        if (this.running()) {
            this.stop(var1, "Stopped.");
        } else {
            this.start(var1);
        }
    }

    public void start(Minecraft var1) {
        if (var1.player != null) {
            HitResult var2 = var1.hitResult;
            if (var2 != null && var2.getType() != Type.MISS) {
                this.refreshPrices(var1);
                this.altarTarget = var2;
                this.altarEntityId = var2 instanceof EntityHitResult var3 ? var3.getEntity().getId() : -1;
                this.interactRetries = 0;
                this.failedDonations = 0;
                this.failedRestocks = 0;
                this.checkedSinceEmpty = false;
                this.ranFullInvSequence = false;
                this.checkedSinceEmpty = true;
                this.sellFailed.clear();
                say(
                    var1,
                    ChatFormatting.GREEN,
                    "Started. Altar locked to the " + (this.altarEntityId >= 0 ? "entity" : "block") + " you're looking at. Press the toggle key to stop."
                );
                if (this.cfg.restockEnabled) {
                    this.startClaim(var1, "Checking your buy orders first...");
                } else {
                    this.go(AltarMacro.State.PREP, 0);
                }
            } else {
                say(var1, ChatFormatting.RED, "Look at the Draconic Altar, then start the macro.");
            }
        }
    }

    public void resumeStep(Minecraft var1) {
        if (this.state != AltarMacro.State.IDLE) {
            this.runner = null;
            this.interactRetries = 0;
            this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
        }
    }

    public void stop(Minecraft var1, String var2) {
        Guard.clear();
        this.stopTurning();
        this.state = AltarMacro.State.IDLE;
        this.runner = null;
        say(var1, ChatFormatting.YELLOW, var2);
        this.printStats(var1);
        this.bankProfit();
    }

    public void resetBanked() {
        this.banked = 0.0;
    }

    public void bankProfit() {
        double var1 = this.tracker.profit(this.cfg);
        if (this.cfg.stats == null) {
            this.cfg.stats = new MacroConfig.Stats();
        }

        this.cfg.stats.altarProfit = this.cfg.stats.altarProfit + (var1 - this.banked);
        this.banked = var1;
        this.cfg.save();
    }

    public double lifetimeAltarProfit() {
        return (this.cfg.stats == null ? 0.0 : this.cfg.stats.altarProfit) + this.tracker.profit(this.cfg) - this.banked;
    }

    public void tick(Minecraft var1) {
        if (this.state == AltarMacro.State.IDLE) {
            if (this.orderFilled && this.cfg.autoClaimWhenIdle && var1.player != null && var1.gameMode != null && var1.gui.screen() == null) {
                say(var1, ChatFormatting.AQUA, "Buy order filled, claiming...");
                this.runner = new SequenceRunner("claim", this.cfg.claimSequence, this.cfg);
                this.orderFilled = false;
                this.go(AltarMacro.State.CLAIM_ONLY, this.cfg.actionDelayTicks);
            }
        } else if (!Guard.paused()) {
            LocalPlayer var2 = var1.player;
            if (var2 != null && var1.gameMode != null) {
                this.refreshPrices(var1);
                if (this.cooldown > 0) {
                    this.cooldown--;
                } else {
                    this.stateTicks++;
                    switch (this.state) {
                        case CLAIM_ONLY:
                        case CLAIM:
                            SequenceRunner.Result var5 = this.runner.tick(var1);
                            if (var5 == SequenceRunner.Result.RUNNING) {
                                return;
                            }

                            if (var5 == SequenceRunner.Result.FAILED) {
                                say(var1, ChatFormatting.RED, "Claim failed: " + this.runner.failReason());
                                if (var1.gui.screen() != null) {
                                    var2.closeContainer();
                                }
                            }

                            if (var5 == SequenceRunner.Result.DONE) {
                                this.ordersOutstanding = this.runner.checked("$ORDER");
                                say(var1, ChatFormatting.GRAY, this.ordersOutstanding ? "A fragment buy order is still open." : "No open fragment buy order.");
                            }

                            if (this.state == AltarMacro.State.CLAIM_ONLY) {
                                this.state = AltarMacro.State.IDLE;
                                this.runner = null;
                            } else if (var5 == SequenceRunner.Result.DONE && this.cfg.restockEnabled && !this.ordersOutstanding) {
                                say(var1, ChatFormatting.AQUA, "Placing the next buy order...");
                                this.runner = new SequenceRunner("buy order", this.cfg.buyOrderSequence, this.cfg);
                                this.go(AltarMacro.State.BUY, this.cfg.actionDelayTicks);
                            } else {
                                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
                            }
                            break;
                        case SELL:
                            SequenceRunner.Result var4 = this.runner.tick(var1);
                            if (var4 == SequenceRunner.Result.RUNNING) {
                                return;
                            }

                            if (var4 == SequenceRunner.Result.DONE) {
                                say(var1, ChatFormatting.AQUA, "Sell offer placed for " + this.sellingItem.name + ".");
                            } else {
                                say(
                                    var1,
                                    ChatFormatting.RED,
                                    "Sell offer for " + this.sellingItem.name + " failed (" + this.runner.failReason() + "). Skipping it this session."
                                );
                                this.sellFailed.add(this.sellingItem.name);
                                if (var1.gui.screen() != null) {
                                    var2.closeContainer();
                                }
                            }

                            this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
                            break;
                        case PREP:
                            this.prep(var1, var2);
                            break;
                        case INTERACT:
                            this.interact(var1, var2);
                            break;
                        case WAIT_GUI:
                            this.waitGui(var1);
                            break;
                        case CONFIRM:
                            this.confirm(var1);
                            break;
                        case SETTLE:
                            this.settle(var1, var2);
                            break;
                        case NEXT_IN_GUI:
                            this.nextInGui(var1, var2);
                            break;
                        case BUY:
                            SequenceRunner.Result var3 = this.runner.tick(var1);
                            if (var3 == SequenceRunner.Result.DONE) {
                                this.ordersOutstanding = true;
                                say(var1, ChatFormatting.AQUA, "Buy order placed. It gets claimed as soon as it fills.");
                                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
                            } else if (var3 == SequenceRunner.Result.FAILED) {
                                this.stop(var1, "Buy order failed: " + this.runner.failReason());
                            }
                            break;
                        case WAIT_ORDERS:
                            if (this.orderFilled || this.stateTicks >= this.cfg.orderWaitTicks) {
                                this.startClaim(var1);
                            }
                            break;
                        case CRAFT:
                            this.craft(var1, var2);
                            break;
                        case FULL_INV_SEQ:
                            this.runSequence(var1, AltarMacro.State.PREP, "Ran full-inventory sequence.");
                    }
                }
            } else {
                this.state = AltarMacro.State.IDLE;
            }
        }
    }

    private void prep(Minecraft var1, LocalPlayer var2) {
        if (this.cfg.maxDonations > 0 && this.tracker.donations >= this.cfg.maxDonations) {
            this.stop(var1, "Reached maxDonations (" + this.cfg.maxDonations + ").");
        } else if (InventoryHelper.freeSlots(var2) < this.cfg.minFreeSlots) {
            if (!this.cfg.fullInventorySequence.isEmpty() && !this.ranFullInvSequence) {
                this.ranFullInvSequence = true;
                say(var1, ChatFormatting.GOLD, "Inventory full, running fullInventorySequence...");
                this.runner = new SequenceRunner("full inventory", this.cfg.fullInventorySequence, this.cfg);
                this.go(AltarMacro.State.FULL_INV_SEQ, 0);
            } else {
                alert(var1);
                this.stop(var1, "Inventory is full! (" + InventoryHelper.freeSlots(var2) + " free slots)");
            }
        } else {
            this.ranFullInvSequence = false;
            if (var1.gui.screen() != null) {
                var2.closeContainer();
                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
            } else if (this.orderFilled) {
                this.startClaim(var1, "Buy order filled, claiming...");
            } else {
                if (this.cfg.autoSellEnabled) {
                    for (MacroConfig.SellItem var4 : this.cfg.autoSell) {
                        if (!this.sellFailed.contains(var4.name)) {
                            int var5 = InventoryHelper.count(var2, var4.name);
                            if (var5 >= var4.minCount) {
                                say(var1, ChatFormatting.AQUA, "You have " + var5 + "x " + var4.name + ", putting up a sell offer...");
                                this.sellingItem = var4;
                                this.runner = new SequenceRunner("sell " + var4.name, this.cfg.sellSequence(var4), this.cfg);
                                this.go(AltarMacro.State.SELL, 0);
                                return;
                            }
                        }
                    }
                }

                for (String var9 : this.cfg.donateItems) {
                    int var10 = InventoryHelper.find(var2, var9);
                    if (var10 >= 0) {
                        if (var10 < 9) {
                            var2.getInventory().setSelectedSlot(var10);
                            this.currentItem = var9;
                            this.go(AltarMacro.State.INTERACT, this.cfg.actionDelayTicks);
                        } else {
                            int var6 = Math.clamp((long)this.cfg.hotbarSlot, 0, 8);
                            InventoryHelper.swapToHotbar(var1, var10, var6);
                            var2.getInventory().setSelectedSlot(var6);
                            this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
                        }

                        return;
                    }
                }

                if (this.cfg.restockEnabled && !this.checkedSinceEmpty) {
                    this.checkedSinceEmpty = true;
                    this.startClaim(var1, "Out of boots, claiming fragment orders...");
                } else if (this.failedRestocks >= this.cfg.maxFailedRestocks) {
                    this.stop(var1, "Restocked " + this.failedRestocks + " times without getting donate items, stopping.");
                } else {
                    int var8 = InventoryHelper.count(var2, this.cfg.craftIngredient);
                    if (this.cfg.craftIngredientPerItem > 0 && var8 >= this.cfg.craftIngredientPerItem) {
                        say(var1, ChatFormatting.AQUA, "Crafting from " + var8 + "x " + this.cfg.craftIngredient + "...");
                        this.donatedThisBatch = 0;
                        this.craftsLeft = Math.max(1, this.cfg.craftsPerRestock);
                        this.runner = new SequenceRunner("craft", this.cfg.craftSequence, this.cfg);
                        this.go(AltarMacro.State.CRAFT, 0);
                    } else if (!this.cfg.restockEnabled) {
                        this.stop(var1, "Out of items to donate.");
                    } else if (this.ordersOutstanding) {
                        say(var1, ChatFormatting.AQUA, "Out of boots, waiting for the buy order to fill...");
                        this.go(AltarMacro.State.WAIT_ORDERS, 0);
                    } else {
                        say(var1, ChatFormatting.AQUA, "Out of donate items (" + var8 + "x " + this.cfg.craftIngredient + "), placing buy orders...");
                        this.runner = new SequenceRunner("buy order", this.cfg.buyOrderSequence, this.cfg);
                        this.go(AltarMacro.State.BUY, 0);
                    }
                }
            }
        }
    }

    private void interact(Minecraft var1, LocalPlayer var2) {
        if (this.crosshairOnAltar(var1)) {
            this.stopTurning();
            this.before = InventoryHelper.snapshot(var2);
            this.currentItemCountBefore = InventoryHelper.count(var2, this.currentItem);
            KeyMapping.click(KeyMappingHelper.getBoundKeyOf(var1.options.keyUse));
            this.interactRetries++;
            this.go(this.cfg.altarOpensGui ? AltarMacro.State.WAIT_GUI : AltarMacro.State.SETTLE, 0);
        } else if (!(this.altarTarget instanceof EntityHitResult) || var1.level != null && var1.level.getEntity(this.altarEntityId) != null) {
            if (this.stateTicks > 60) {
                this.stop(var1, "Can't get the altar under the crosshair. Stand closer, look at it and start again.");
            } else {
                float[] var3 = Rotator.anglesTo(var2.getEyePosition(), this.altarTarget.getLocation());
                Rotator.lookAt(var3[0], var3[1]);
                this.turning = true;
            }
        } else {
            this.stop(var1, "Altar entity is gone (moved too far away?).");
        }
    }

    private void stopTurning() {
        if (this.turning) {
            Rotator.release();
        }

        this.turning = false;
    }

    private boolean crosshairOnAltar(Minecraft var1) {
        HitResult var2 = var1.hitResult;
        if (var2 instanceof BlockHitResult var3 && this.altarTarget instanceof BlockHitResult var4) {
            return var2.getType() == Type.BLOCK && var3.getBlockPos().equals(var4.getBlockPos());
        } else {
            return var2 instanceof EntityHitResult var6 ? var6.getEntity().getId() == this.altarEntityId : false;
        }
    }

    private void waitGui(Minecraft var1) {
        if (InventoryHelper.screenTitleContains(var1, this.cfg.altarGuiTitle)) {
            this.go(AltarMacro.State.CONFIRM, this.cfg.actionDelayTicks);
        } else if (this.stateTicks > this.cfg.guiTimeoutTicks) {
            if (this.interactRetries < 3) {
                this.go(AltarMacro.State.INTERACT, this.cfg.actionDelayTicks);
            } else {
                this.stop(var1, "Altar GUI \"" + this.cfg.altarGuiTitle + "\" didn't open after 3 tries. Check altarGuiTitle in the config.");
            }
        }
    }

    private void confirm(Minecraft var1) {
        int var2 = -1;
        if (this.cfg.altarConfirmItem != null && !this.cfg.altarConfirmItem.isBlank()) {
            var2 = InventoryHelper.findContainerSlot(var1, this.cfg.altarConfirmItem);
        }

        if (var2 < 0 && this.cfg.altarConfirmSlot >= 0) {
            var2 = this.cfg.altarConfirmSlot;
        }

        if (var2 < 0) {
            if (this.stateTicks > this.cfg.guiTimeoutTicks / 2) {
                this.stop(var1, "No \"" + this.cfg.altarConfirmItem + "\" button in the altar GUI. Check altarConfirmItem / altarConfirmSlot.");
            }
        } else {
            this.before = InventoryHelper.snapshot(var1.player);
            this.currentItemCountBefore = InventoryHelper.count(var1.player, this.currentItem);
            InventoryHelper.click(var1, var2, 0, ContainerInput.PICKUP);
            this.go(AltarMacro.State.SETTLE, 0);
        }
    }

    private void settle(Minecraft var1, LocalPlayer var2) {
        if (this.stateTicks >= this.cfg.settleTicks) {
            if (this.cfg.closeAltarGuiAfterDonate && var1.gui.screen() != null) {
                var2.closeContainer();
            }

            boolean var3 = InventoryHelper.screenTitleContains(var1, this.cfg.altarGuiTitle);
            this.interactRetries = 0;
            int var4 = InventoryHelper.count(var2, this.currentItem);
            if (var4 >= this.currentItemCountBefore) {
                this.failedDonations++;
                say(var1, ChatFormatting.RED, "Sacrifice didn't take a \"" + this.currentItem + "\" (" + this.failedDonations + "/3).");
                if (this.failedDonations >= 3) {
                    this.stop(var1, "Altar keeps refusing the item, stopping.");
                } else {
                    this.go(var3 ? AltarMacro.State.CONFIRM : AltarMacro.State.PREP, this.cfg.settleTicks);
                }
            } else {
                this.failedDonations = 0;
                this.failedRestocks = 0;
                DragonCalc.Result var5 = DragonCalc.forItem(this.currentItem, this.cfg);
                this.tracker.recordDonation(this.currentItem, var5 == null ? 0.0 : var5.profit());
                this.donatedThisBatch++;
                say(
                    var1,
                    ChatFormatting.GRAY,
                    "#"
                        + this.tracker.donations
                        + " sacrificed "
                        + this.currentItem
                        + " | actual "
                        + DragonCalc.signed(this.tracker.profit(this.cfg))
                        + " (est "
                        + DragonCalc.signed(this.tracker.estimated)
                        + ")"
                );
                this.go(var3 ? AltarMacro.State.NEXT_IN_GUI : AltarMacro.State.PREP, this.cfg.actionDelayTicks);
            }
        }
    }

    private void nextInGui(Minecraft var1, LocalPlayer var2) {
        if (!InventoryHelper.screenTitleContains(var1, this.cfg.altarGuiTitle)) {
            this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
        } else {
            boolean var3 = this.cfg.autoSellEnabled
                && this.cfg
                    .autoSell
                    .stream()
                    .anyMatch(var2xx -> !this.sellFailed.contains(var2xx.name) && InventoryHelper.count(var2, var2xx.name) >= var2xx.minCount);
            if (!this.orderFilled
                && !var3
                && InventoryHelper.freeSlots(var2) >= this.cfg.minFreeSlots
                && (this.cfg.maxDonations <= 0 || this.tracker.donations < this.cfg.maxDonations)) {
                for (String var5 : this.cfg.donateItems) {
                    int var6 = InventoryHelper.find(var2, var5);
                    if (var6 >= 0) {
                        if (var6 < 9) {
                            var2.getInventory().setSelectedSlot(var6);
                            this.currentItem = var5;
                            this.go(AltarMacro.State.CONFIRM, this.cfg.actionDelayTicks);
                        } else {
                            int var7 = Math.clamp((long)this.cfg.hotbarSlot, 0, 8);
                            int var8 = InventoryHelper.menuSlotForInventory(var1, var6);
                            if (var8 < 0) {
                                var2.closeContainer();
                                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
                                return;
                            }

                            InventoryHelper.click(var1, var8, var7, ContainerInput.SWAP);
                            var2.getInventory().setSelectedSlot(var7);
                            this.go(AltarMacro.State.NEXT_IN_GUI, this.cfg.actionDelayTicks);
                        }

                        return;
                    }
                }

                var2.closeContainer();
                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
            } else {
                var2.closeContainer();
                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
            }
        }
    }

    public double progress(Minecraft var1) {
        if (var1.player == null) {
            return -1.0;
        } else if (this.state == AltarMacro.State.WAIT_ORDERS) {
            return Math.min(1.0, (double)this.stateTicks / Math.max(1, this.cfg.orderWaitTicks));
        } else if (this.state == AltarMacro.State.IDLE) {
            return -1.0;
        } else {
            int var2 = 0;

            for (String var4 : this.cfg.donateItems) {
                var2 += InventoryHelper.count(var1.player, var4);
            }

            int var5 = this.donatedThisBatch + var2;
            return var5 == 0 ? -1.0 : (double)this.donatedThisBatch / var5;
        }
    }

    public int bootsLeft(Minecraft var1) {
        if (var1.player == null) {
            return 0;
        } else {
            int var2 = 0;

            for (String var4 : this.cfg.donateItems) {
                var2 += InventoryHelper.count(var1.player, var4);
            }

            return var2;
        }
    }

    private void craft(Minecraft var1, LocalPlayer var2) {
        SequenceRunner.Result var3 = this.runner.tick(var1);
        if (var3 != SequenceRunner.Result.RUNNING) {
            if (var3 == SequenceRunner.Result.FAILED) {
                say(var1, ChatFormatting.RED, "Craft failed: " + this.runner.failReason());
                this.craftsLeft = 0;
                if (var1.gui.screen() != null) {
                    var2.closeContainer();
                }
            } else {
                this.craftsLeft--;
            }

            if (this.craftsLeft > 0) {
                this.runner = new SequenceRunner("craft", this.cfg.craftSequence, this.cfg);
                this.go(AltarMacro.State.CRAFT, this.cfg.actionDelayTicks);
            } else {
                boolean var4 = this.cfg.donateItems.stream().anyMatch(var1x -> InventoryHelper.find(var2, var1x) >= 0);
                if (!var4) {
                    this.failedRestocks++;
                }

                this.go(AltarMacro.State.PREP, this.cfg.actionDelayTicks);
            }
        }
    }

    private void runSequence(Minecraft var1, AltarMacro.State var2, String var3) {
        SequenceRunner.Result var4 = this.runner.tick(var1);
        if (var4 == SequenceRunner.Result.DONE) {
            say(var1, ChatFormatting.AQUA, var3);
            this.go(var2, this.cfg.actionDelayTicks);
        } else if (var4 == SequenceRunner.Result.FAILED) {
            this.stop(var1, "Sequence failed: " + this.runner.failReason());
        }
    }

    private void go(AltarMacro.State var1, int var2) {
        this.state = var1;
        this.stateTicks = 0;
        this.cooldown = var2 > 0 ? var2 + this.cfg.jitter() : 0;
    }

    private void startClaim(Minecraft var1) {
        this.startClaim(var1, "Claiming buy order...");
    }

    private void startClaim(Minecraft var1, String var2) {
        this.orderFilled = false;
        say(var1, ChatFormatting.AQUA, var2);
        this.runner = new SequenceRunner("claim", this.cfg.claimSequence, this.cfg);
        this.go(AltarMacro.State.CLAIM, 0);
    }

    private void refreshPrices(Minecraft var1) {
        if (!this.fetching && !PriceService.fresh()) {
            this.fetching = true;
            PriceService.refresh(PriceService.allIds(this.cfg))
                .whenComplete(
                    (var2, var3) -> {
                        this.fetching = false;
                        if (var3 != null || var2 != null && !var2.isEmpty()) {
                            var1.execute(
                                () -> say(
                                    var1,
                                    ChatFormatting.RED,
                                    "Couldn't fetch some Cofl prices" + (var2 == null ? "" : ": " + String.join(", ", var2)) + ". Profit may be off."
                                )
                            );
                        }
                    }
                );
        }
    }

    public void onChat(Minecraft var1, Component var2) {
        if (var1.player != null) {
            String var3 = ChatFormatting.stripFormatting(var2.getString());
            if (var3 != null) {
                Matcher var4 = FILLED.matcher(var3);
                if (var4.find() && var4.group(2).toLowerCase(Locale.ROOT).contains(this.cfg.craftIngredient.toLowerCase(Locale.ROOT))) {
                    this.orderFilled = true;
                }

                if (this.state != AltarMacro.State.IDLE) {
                    if (var3.startsWith("BONUS LOOT!") && var3.contains("You also received")) {
                        this.tracker.bonusHits++;
                    }

                    String var5 = this.tracker.recordClaim(var3);
                    if (var5 != null) {
                        say(var1, ChatFormatting.AQUA, "Bought " + var5);
                        if (var5.toLowerCase(Locale.ROOT).contains(this.cfg.craftIngredient.toLowerCase(Locale.ROOT))) {
                            this.ordersOutstanding = false;
                        }
                    }

                    String var6 = this.tracker.recordChat(var3.trim(), var1.player.getScoreboardName(), this.cfg);
                    if (var6 != null) {
                        say(
                            var1,
                            ChatFormatting.LIGHT_PURPLE,
                            "+"
                                + var6
                                + " ("
                                + DragonCalc.coins(
                                    ProfitTracker.priceOf(var6.substring(var6.indexOf("x ") + 2), this.cfg)
                                        * Integer.parseInt(var6.substring(0, var6.indexOf(120)))
                                )
                                + ")"
                        );
                    }
                }
            }
        }
    }

    public void printStats(Minecraft var1) {
        say(var1, ChatFormatting.GOLD, "--- Altar stats: " + this.tracker.donations + " donations ---");
        this.tracker.donated.forEach((var1xx, var2) -> say(var1, ChatFormatting.RED, "  - " + var2 + "x " + var1xx));
        this.tracker.received.forEach((var1xx, var2) -> say(var1, ChatFormatting.GREEN, "  + " + var2 + "x " + var1xx));
        say(
            var1,
            ChatFormatting.GOLD,
            "  Actual profit: "
                + DragonCalc.signed(this.tracker.profit(this.cfg))
                + " ("
                + DragonCalc.signed(this.tracker.profitPerHour(this.cfg))
                + "/h)  |  Estimated: "
                + DragonCalc.signed(this.tracker.estimated)
        );
        if (this.tracker.coinsSpent > 0.0) {
            say(var1, ChatFormatting.GRAY, "  Spent on buy orders: " + DragonCalc.coins(this.tracker.coinsSpent));
        }
    }

    public static void say(Minecraft var0, ChatFormatting var1, String var2) {
        if (var0.player != null) {
            var0.player.sendSystemMessage(Component.literal("[Hearth] ").withStyle(ChatFormatting.GOLD).append(Component.literal(var2).withStyle(var1)));
        }
    }

    private static void alert(Minecraft var0) {
        var0.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.0F));
    }

    private static enum State {
        IDLE,
        CLAIM_ONLY,
        SELL,
        PREP,
        INTERACT,
        WAIT_GUI,
        CONFIRM,
        SETTLE,
        NEXT_IN_GUI,
        BUY,
        WAIT_ORDERS,
        CLAIM,
        CRAFT,
        FULL_INV_SEQ;
    }
}
