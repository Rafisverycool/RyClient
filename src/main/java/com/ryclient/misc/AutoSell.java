package com.ryclient.misc;

import com.ryclient.RyClient;
import com.ryclient.altar.macro.AltarMacro;
import com.ryclient.core.Failsafes;
import com.ryclient.core.Log;
import com.ryclient.core.inventory.InventoryHelper;
import com.ryclient.npc.NpcFinder;
import com.ryclient.npc.NpcQuest;
import com.ryclient.npc.NpcWiki;
import com.ryclient.pathfinding.Walker;
import com.ryclient.pathfinding.travel.Travel;
import com.ryclient.pathfinding.travel.TravelModes;
import com.ryclient.rotation.Rotator;
import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Auto sell (Misc, on by default): when the inventory fills up during a macro, sells it.
 *
 * <p>With a Booster Cookie: holds the macro, {@code /bz} → "Sell Inventory Now" → confirm, then {@code /trade} and sells
 * the stackable leftovers (bazaar can't take them) to the NPC, then lets the macro carry on. Without a cookie (/bz
 * answers "Cookie Buff"): stops the macro, warps to the Hub, walks to the Builder and sells the stackables there.
 *
 * <p>Only stackable items outside the hotbar are sold to NPCs: tools, weapons, armour and the hotbar are never touched.
 */
public final class AutoSell {
    private enum Phase { IDLE, BZ, BZ_SELL, BZ_CONFIRM, TRADE, TRADE_SELL, WARP, LAND, WALK, CLICK, NPC_SELL }

    private static Phase phase = Phase.IDLE;
    private static int ticks;
    private static int total;
    private static int clicks;
    private static long cooldownUntil;
    private static volatile boolean noCookie;
    private static Level level;
    private static Vec3 from;
    private static Vec3 goal;
    private static boolean manual;

    static {
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay && phase == Phase.BZ) {
                String s = ChatFormatting.stripFormatting(msg.getString());
                if (s != null && s.toLowerCase(Locale.ROOT).contains("cookie buff")) {
                    noCookie = true;
                }
            }
        });
    }

    private AutoSell() {
    }

    private static boolean enabled() {
        return RyClient.config() != null && RyClient.config().visuals != null && RyClient.config().visuals.autoSell;
    }

    /** Selling right now: the macros are held (Hiccup) while it does. */
    public static boolean busy() {
        return phase != Phase.IDLE;
    }

    /** /h autosell: sell now. */
    public static void start(Minecraft mc) {
        if (mc.player == null || busy()) {
            return;
        }
        manual = true;
        begin(mc);
    }

    public static void stop(Minecraft mc, String why) {
        if (phase == Phase.IDLE) {
            return;
        }
        set(Phase.IDLE);
        Walker.stop();
        if (mc.player != null && mc.gui.screen() != null) {
            mc.player.closeContainer();
        }
        cooldownUntil = System.currentTimeMillis() + 60_000L;
        if (why != null) {
            AltarMacro.say(mc, ChatFormatting.YELLOW, "Auto sell: " + why);
        }
    }

    private static void begin(Minecraft mc) {
        Log.log("autosell", "inventory full: selling");
        AltarMacro.say(mc, ChatFormatting.GOLD, "Auto sell: inventory full, selling.");
        total = 0;
        clicks = 0;
        if (noCookie) {
            startTrip(mc);
        } else if (com.ryclient.npc.QuestRunner.running()) {
            // quests on: "Sell Inventory Now" can't leave the quest's items alone, so only the NPC (it skips them)
            set(Phase.TRADE);
            mc.player.connection.sendCommand("trade");
            Failsafes.expectMenu(5000L);
        } else {
            set(Phase.BZ);
            mc.player.connection.sendCommand("bz");
            Failsafes.expectMenu(5000L);
        }
    }

    private static void set(Phase to) {
        phase = to;
        ticks = 0;
    }

    /** Every tick, before the macros. */
    public static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.getConnection() == null) {
            if (busy()) {
                set(Phase.IDLE);
            }
            return;
        }
        if (phase == Phase.IDLE) {
            if (enabled() && System.currentTimeMillis() > cooldownUntil && mc.gui.screen() == null
                && Failsafes.watching() && InventoryHelper.freeSlots(p) == 0) {
                manual = false;
                begin(mc);
            }
            return;
        }
        ticks++;
        if (++total > 20 * 180) {
            stop(mc, "took too long, gave up.");
            return;
        }
        if (phase.ordinal() >= Phase.WARP.ordinal()) {
            Failsafes.expectMove(3000L);
        }
        Failsafes.expectMenu(3000L);
        switch (phase) {
            case BZ -> {
                if (InventoryHelper.screenTitleContains(mc, "Bazaar")) {
                    set(Phase.BZ_SELL);
                } else if (noCookie) {
                    AltarMacro.say(mc, ChatFormatting.YELLOW, "Auto sell: no Booster Cookie, going to the Builder in the Hub.");
                    startTrip(mc);
                } else if (ticks > 80) {
                    stop(mc, "/bz didn't open.");
                }
            }
            case BZ_SELL -> {
                if (ticks < 8) {
                    break;
                }
                int slot = InventoryHelper.findContainerSlot(mc, "Sell Inventory Now");
                if (slot >= 0 && ticks == 8) {
                    InventoryHelper.click(mc, slot, 0, ContainerInput.PICKUP);
                } else if (ticks > 8 && !InventoryHelper.screenTitleContains(mc, "Bazaar") || slot < 0 && ticks > 30) {
                    set(Phase.BZ_CONFIRM);
                }
            }
            case BZ_CONFIRM -> {
                if (ticks == 8) {
                    int slot = InventoryHelper.findContainerSlot(mc, "Selling whole inventory");
                    if (slot < 0) {
                        slot = InventoryHelper.findContainerSlot(mc, "Confirm");
                    }
                    if (slot >= 0) {
                        InventoryHelper.click(mc, slot, 0, ContainerInput.PICKUP);
                    }
                } else if (ticks == 24) {
                    p.closeContainer();
                } else if (ticks == 32) {
                    set(Phase.TRADE);
                    p.connection.sendCommand("trade");
                }
            }
            case TRADE -> {
                if (InventoryHelper.containerScreen(mc) != null && ticks > 6) {
                    set(Phase.TRADE_SELL);
                } else if (ticks > 80) {
                    finish(mc, "sold to the Bazaar (/trade didn't open).");
                }
            }
            case TRADE_SELL, NPC_SELL -> {
                if (InventoryHelper.containerScreen(mc) == null) {
                    finish(mc, "the menu closed.");
                } else if (ticks % 4 == 0 && !sellOne(mc, p)) {
                    p.closeContainer();
                    finish(mc, "done, " + InventoryHelper.freeSlots(p) + " free slots.");
                }
            }
            case WARP -> {
                if (mc.level != level || p.position().distanceTo(from) > 12.0) {
                    set(Phase.LAND);
                } else if (ticks > 200) {
                    stop(mc, "/warp hub didn't move you.");
                }
            }
            case LAND -> {
                if (ticks > 40 && ("Hub".equalsIgnoreCase(NpcFinder.area(mc)) || ticks > 120)) {
                    Walker.stop();
                    goal = null;
                    set(Phase.WALK);
                }
            }
            case WALK -> {
                NpcWiki.Place b = builder();
                if (b == null) {
                    stop(mc, "don't know where the Builder is (NPC list not loaded).");
                    break;
                }
                Vec3 npc = new Vec3(b.x(), b.y(), b.z());
                if (p.getEyePosition().distanceTo(npc.add(0.0, 1.0, 0.0)) <= 4.0 && NpcQuest.npcEntity(mc, b) != null) {
                    Walker.stop();
                    set(Phase.CLICK);
                    break;
                }
                Walker.Status s = Travel.walkTo(TravelModes.Module.NPC, mc, p, npc, 2.5, null);
                if (s == Walker.Status.FAILED && ticks > 100) {
                    stop(mc, "couldn't find a way to the Builder.");
                }
            }
            case CLICK -> {
                if (InventoryHelper.containerScreen(mc) != null) {
                    set(Phase.NPC_SELL);
                    break;
                }
                Entity npc = NpcQuest.npcEntity(mc, builder());
                if (npc == null) {
                    if (ticks > 60) {
                        stop(mc, "no Builder found.");
                    }
                    break;
                }
                Vec3 aim = npc.getBoundingBox().getCenter();
                float[] a = Rotator.anglesTo(p.getEyePosition(), aim);
                Rotator.lookAt(a[0], a[1]);
                if (ticks == 12 || ticks > 12 && ticks % 20 == 0) {
                    mc.gameMode.interact(p, npc, new EntityHitResult(npc, aim), InteractionHand.MAIN_HAND);
                    if (++clicks > 6) {
                        stop(mc, "clicked the Builder but no menu opened.");
                    }
                }
            }
            default -> {
            }
        }
    }

    private static void finish(Minecraft mc, String what) {
        boolean trip = phase == Phase.NPC_SELL;
        set(Phase.IDLE);
        cooldownUntil = System.currentTimeMillis() + 30_000L;
        Log.log("autosell", what);
        AltarMacro.say(mc, ChatFormatting.GREEN, "Auto sell: " + what + (trip ? " Start your macro again when you're ready." : ""));
    }

    /** Sells one stackable item from the main inventory (never the hotbar) into the open NPC menu. False: none left. */
    private static boolean sellOne(Minecraft mc, LocalPlayer p) {
        for (int i = 9; i < 36; i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st.isEmpty() || st.getMaxStackSize() <= 1) {
                continue;
            }
            String n = InventoryHelper.name(st);
            if (n.contains("SkyBlock Menu") || n.contains("Quiver") || com.ryclient.npc.QuestData.protectedItem(n)) {
                continue;
            }
            int slot = InventoryHelper.menuSlotForInventory(mc, i);
            if (slot < 0) {
                continue;
            }
            InventoryHelper.click(mc, slot, 0, ContainerInput.PICKUP);
            return true;
        }
        return false;
    }

    private static NpcWiki.Place builder() {
        for (NpcWiki.Place pl : NpcWiki.search("Builder")) {
            if (pl.name().equalsIgnoreCase("Builder") && "Hub".equalsIgnoreCase(pl.island())) {
                return pl;
            }
        }
        return null;
    }

    /** No cookie: stop the macro (it can't carry on from the Hub), warp there and walk to the Builder. */
    private static void startTrip(Minecraft mc) {
        LocalPlayer p = mc.player;
        com.ryclient.mining.Commissions.stop(mc, null);
        com.ryclient.pathfinding.Routes.stop(mc, null);
        com.ryclient.mining.Miner.stop(mc, null);
        com.ryclient.foraging.Forager.stop(mc, null);
        com.ryclient.hunting.Hunter.stop(mc, null);
        com.ryclient.hunting.Catcher.stop(mc, null);
        com.ryclient.combat.Fighter.stop(mc, null);
        com.ryclient.farming.Farmer.stop(mc, null);
        com.ryclient.farming.PestDestroyer.stop(mc, null);
        RyClient.stopAll(mc);
        if (p.containerMenu != p.inventoryMenu) {
            p.closeContainer();
        }
        level = mc.level;
        from = p.position();
        if ("Hub".equalsIgnoreCase(NpcFinder.area(mc))) {
            set(Phase.WALK);
        } else {
            set(Phase.WARP);
            p.connection.sendCommand("warp hub");
        }
    }
}
