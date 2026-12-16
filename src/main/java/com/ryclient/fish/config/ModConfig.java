package com.ryclient.fish.config;

import com.ryclient.fish.AutoFishClient;
import com.ryclient.gui.Hud;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;

public final class ModConfig extends ModConfigSections {
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("skyblock_autofish.json");
    static ModConfig current = new ModConfig();
    static boolean loadFailed;
    public ModConfig.Item rod = new ModConfig.Item(1);
    public ModConfig.Item weapon = new ModConfig.Item(2);
    public ModConfig.Timing timing = new ModConfig.Timing();
    public ModConfig.Bite bite = new ModConfig.Bite();
    public ModConfig.Combat combat = new ModConfig.Combat();
    public ModConfig.Safety safety = new ModConfig.Safety();
    public boolean showHud = true;
    public ModConfig.Hud hud = new ModConfig.Hud();
    public ModConfig.Sounds sounds = new ModConfig.Sounds();
    public ModConfig.AntiAfk antiAfk = new ModConfig.AntiAfk();
    public ModConfig.Rotation rotation = new ModConfig.Rotation();
    public com.ryclient.pathfinding.travel.TravelModes travel = new com.ryclient.pathfinding.travel.TravelModes();
    public ModConfig.Mining mining = new ModConfig.Mining();
    public ModConfig.Foraging forage = new ModConfig.Foraging();
    public ModConfig.Failsafe failsafe = new ModConfig.Failsafe();
    public ModConfig.Hunting hunt = new ModConfig.Hunting();
    public ModConfig.Farming farm = new ModConfig.Farming();
    public ModConfig.Books books = new ModConfig.Books();
    public ModConfig.CarnivalCfg carnival = new ModConfig.CarnivalCfg();
    public double freecamSpeed = 0.6;
    public int freecamKey = -1;
    public int pipKey = -1;
    public int pipWidth = 480;
    public int pipHeight = 270;
    public boolean pipBorderless = true;
    public ModConfig.Catching katch = new ModConfig.Catching();
    public ModConfig.Fighting fight = new ModConfig.Fighting();
    public boolean discordRpc = true;
    public int forageKey = -1;
    public int toggleKey = -1;
    public int hudKey = -1;
    public int lookDownKey = -1;

    public static ModConfig get() {
        return current;
    }

    public static Path path() {
        return PATH;
    }

    public static boolean reload() {
        try {
            if (Files.notExists(PATH)) {
                current = new ModConfig();
                current.sanitize();
                Files.createDirectories(PATH.getParent());
                Files.writeString(PATH, GSON.toJson(current), StandardCharsets.UTF_8);
                loadFailed = false;
                return true;
            } else {
                ModConfig var0 = (ModConfig)GSON.fromJson(Files.readString(PATH, StandardCharsets.UTF_8), ModConfig.class);
                if (var0 == null) {
                    throw new JsonParseException("the file is empty");
                } else {
                    var0.sanitize();
                    current = var0;
                    loadFailed = false;
                    return true;
                }
            }
        } catch (IOException | JsonParseException var11) {
            AutoFishClient.LOGGER.error("Could not read {}", PATH, var11);
            loadFailed = true;
            return false;
        }
    }

    public static boolean canSave() {
        return !loadFailed;
    }

    public void save() {
        if (!loadFailed) {
            try {
                Files.writeString(PATH, GSON.toJson(this), StandardCharsets.UTF_8);
            } catch (IOException var2) {
                AutoFishClient.LOGGER.error("Could not save {}", PATH, var2);
            }
        }
    }

    void sanitize() {
        ModConfig var1 = new ModConfig();
        if (this.rod == null) {
            this.rod = var1.rod;
        }

        if (this.weapon == null) {
            this.weapon = var1.weapon;
        }

        if (this.timing == null) {
            this.timing = var1.timing;
        }

        if (this.bite == null) {
            this.bite = var1.bite;
        }

        if (this.combat == null) {
            this.combat = var1.combat;
        }

        if (this.safety == null) {
            this.safety = var1.safety;
        }

        if (this.hud == null) {
            this.hud = var1.hud;
        }

        if (this.hud.corner == null) {
            this.hud.corner = ModConfig.Corner.TOP_LEFT;
        }

        this.hud.customX = Math.clamp(this.hud.customX, 0.0, 1.0);
        this.hud.customY = Math.clamp(this.hud.customY, 0.0, 1.0);
        this.hud.opacityPercent = Math.clamp((long)this.hud.opacityPercent, 20, 100);
        sanitize(this.rod);
        sanitize(this.weapon);
        this.timing.castDelayTicks = Math.max(5, this.timing.castDelayTicks);
        this.timing.slotSwitchDelayTicks = Math.max(1, this.timing.slotSwitchDelayTicks);
        this.timing.reelDelayTicks = Math.max(0, this.timing.reelDelayTicks);
        this.timing.pickupDelayTicks = Math.max(5, this.timing.pickupDelayTicks);
        this.timing.castTimeoutTicks = Math.max(10, this.timing.castTimeoutTicks);
        this.timing.biteTimeoutTicks = Math.max(100, this.timing.biteTimeoutTicks);
        this.timing.maxFailuresInRow = Math.max(1, this.timing.maxFailuresInRow);
        if (this.bite.soundIds == null) {
            this.bite.soundIds = var1.bite.soundIds;
        }

        if (this.bite.markerText == null || this.bite.markerText.isBlank()) {
            this.bite.markerText = "!";
        }

        this.bite.markerRange = Math.clamp(this.bite.markerRange, 0.5, 8.0);
        this.bite.markerExtraHeight = Math.clamp(this.bite.markerExtraHeight, 0.0, 12.0);
        this.bite.signalsNeeded = Math.clamp((long)this.bite.signalsNeeded, 1, 3);
        this.bite.settleTicks = Math.max(0, this.bite.settleTicks);
        if (this.combat.extraEntityTypes == null) {
            this.combat.extraEntityTypes = new ArrayList<>();
        }

        if (this.combat.extraNameContains == null) {
            this.combat.extraNameContains = new ArrayList<>();
        }

        if (this.combat.ignoredEntityTypes == null) {
            this.combat.ignoredEntityTypes = new ArrayList<>();
        }

        if (this.sounds == null) {
            this.sounds = var1.sounds;
        }

        if (this.sounds.effect == null) {
            this.sounds.effect = ModConfig.Effect.PLING;
        }

        this.sounds.volumePercent = Math.clamp((long)this.sounds.volumePercent, 0, 400);
        if (this.rotation == null) {
            this.rotation = var1.rotation;
        }

        if (this.travel == null) {
            this.travel = new com.ryclient.pathfinding.travel.TravelModes();
        }

        if (this.rotation.profiles == null) {
            this.rotation.profiles = new HashMap<>();
        }

        if (this.forage == null) {
            this.forage = new ModConfig.Foraging();
        }

        this.forage.sanitize();
        if (this.carnival == null) {
            this.carnival = new ModConfig.CarnivalCfg();
        }

        if (this.books == null) {
            this.books = new ModConfig.Books();
        }

        if (this.farm == null) {
            this.farm = new ModConfig.Farming();
        }

        if (this.hunt == null) {
            this.hunt = new ModConfig.Hunting();
        }

        if (this.hunt.routes == null) {
            this.hunt.routes = new LinkedHashMap<>();
        }

        if (this.hunt.route == null) {
            this.hunt.route = "";
        }

        this.hunt.mode = Math.clamp((long)this.hunt.mode, 0, 1);
        this.hunt.rewarp = Math.clamp((long)this.hunt.rewarp, 0, 2);
        this.hunt.turnSpeed = Math.clamp((long)this.hunt.turnSpeed, 20, 300);
        if (this.fight == null) {
            this.fight = new ModConfig.Fighting();
        }

        this.fight.turnSpeed = Math.clamp((long)this.fight.turnSpeed, 20, 300);
        if (this.katch == null) {
            this.katch = new ModConfig.Catching();
        }

        if (this.katch.targets == null) {
            this.katch.targets = new ArrayList<>();
        }

        this.katch.targets.removeIf(var0 -> var0 == null || var0.name == null);
        this.katch.turnSpeed = Math.clamp((long)this.katch.turnSpeed, 20, 300);
        if (this.failsafe == null) {
            this.failsafe = new ModConfig.Failsafe();
        }

        this.failsafe.sanitize();
        if (this.mining == null) {
            this.mining = var1.mining;
        }

        if (this.mining.failsafeRotation != null) {
            this.failsafe.rotation = this.mining.failsafeRotation;
        }

        if (this.mining.failsafeTeleport != null) {
            this.failsafe.teleport = this.mining.failsafeTeleport;
        }

        this.mining.failsafeRotation = this.mining.failsafeTeleport = null;
        if (this.mining.profiles == null) {
            this.mining.profiles = new HashMap<>();
        }

        this.mining.priority = Math.clamp((long)this.mining.priority, 0, 2);
        this.mining.msbPriority = Math.clamp((long)this.mining.msbPriority, 0, 2);
        this.mining.speed = Math.clamp((long)this.mining.speed, 20, 300);
        this.mining.closerRadius = Math.clamp(this.mining.closerRadius, 1.5, 4.5);
        this.mining.priorityTurn = Math.clamp((long)this.mining.priorityTurn, 0, 180);
        if (this.mining.customBlocks == null) {
            this.mining.customBlocks = new ArrayList<>();
        }

        if (this.mining.commSpots == null) {
            this.mining.commSpots = new HashMap<>();
        }

        if (this.mining.routes == null) {
            this.mining.routes = new LinkedHashMap<>();
        }

        if (this.mining.route == null) {
            this.mining.route = "";
        }

        this.mining.mode = Math.clamp((long)this.mining.mode, 0, 4);
        this.mining.pickaxeSlot = Math.clamp((long)this.mining.pickaxeSlot, 0, 8);
        this.mining.weaponSlot = Math.clamp((long)this.mining.weaponSlot, 0, 8);
        this.mining.waypointOpacity = Math.clamp((long)this.mining.waypointOpacity, 0, 100);
        this.mining.waypointBorder = Math.clamp((long)this.mining.waypointBorder, 0, 100);
        this.mining.scanRange = Math.clamp((long)this.mining.scanRange, 8, 48);
        this.mining.hubSwapSec = Math.clamp((long)this.mining.hubSwapSec, 5, 120);
        // the nuker mines exactly the blocks the macro has selected: no separate list, no "all blocks"
        for (ModConfig.MeteorOptions m : new ModConfig.MeteorOptions[]{this.mining.meteor, this.forage.meteor}) {
            if (m != null) {
                m.listMode = 0;
                m.allBlocks = false;
            }
        }
        this.mining.giveUpSec = Math.clamp((long)this.mining.giveUpSec, 3, 60);
        this.rotation.speed = Math.clamp((long)this.rotation.speed, 20, 300);
        this.rotation.fishSpeed = Math.clamp((long)this.rotation.fishSpeed, 20, 300);
        this.rotation.etherSpeed = this.rotation.etherSpeed <= 0 ? 100 : Math.clamp((long)this.rotation.etherSpeed, 20, 300);
        if (this.rotation.aotvCpsVersion < 1) {
            if (this.rotation.aotvCps == 8.0) {
                this.rotation.aotvCps = 12.0; // old default: faster now
            }
            this.rotation.aotvCpsVersion = 1;
        }
        if (this.rotation.aotvCpsVersion < 2) {
            if (this.rotation.aotvCpsRandom == 20) {
                this.rotation.aotvCpsRandom = 10; // old default: steadier clicking now
            }
            this.rotation.aotvCpsVersion = 2;
        }
        if (this.rotation.aotvCpsVersion < 3) {
            if (this.rotation.aotvCps == 12.0) {
                this.rotation.aotvCps = 20.0; // spam-click like the example recording (~25/s)
            }
            this.rotation.aotvCpsVersion = 3;
        }
        this.rotation.aotvCps = this.rotation.aotvCps <= 0.0 ? 12.0 : Math.max(1.0, Math.min(30.0, this.rotation.aotvCps));
        this.rotation.airMinBlocks = this.rotation.airMinBlocks <= 0 ? 40 : Math.clamp((long)this.rotation.airMinBlocks, 10, 100);
        this.rotation.aotvCpsRandom = Math.clamp((long)this.rotation.aotvCpsRandom, 0, 50);
        this.rotation.aotvSpeed = this.rotation.aotvSpeed <= 0 ? 100 : Math.clamp((long)this.rotation.aotvSpeed, 20, 300);
        if (this.rotation.maxSpeedV < 1) {
            if (this.rotation.maxSpeed == 450) {
                this.rotation.maxSpeed = 720;
            }
            this.rotation.maxSpeedV = 1;
        }
        if (this.rotation.maxSpeed <= 0) {
            this.rotation.maxSpeed = 720;
        }

        this.rotation.maxSpeed = Math.clamp((long)this.rotation.maxSpeed, 120, 2500);
        this.rotation.curve = Math.clamp((long)this.rotation.curve, 0, 300);
        this.rotation.jitter = Math.clamp((long)this.rotation.jitter, 0, 300);
        this.rotation.overshootChance = Math.clamp((long)this.rotation.overshootChance, 0, 100);
        this.rotation.smoothing = Math.clamp((long)this.rotation.smoothing, 0, 300);
        if (this.timing.castDelayMaxTicks < this.timing.castDelayTicks) {
            this.timing.castDelayMaxTicks = Math.max(this.timing.castDelayTicks, (int)Math.round(this.timing.castDelayTicks * 1.3));
        }

        if (this.timing.reelDelayMaxTicks < this.timing.reelDelayTicks) {
            this.timing.reelDelayMaxTicks = Math.max(this.timing.reelDelayTicks, (int)Math.round(this.timing.reelDelayTicks * 1.5));
        }

        this.bite.mode = Math.clamp((long)this.bite.mode, 0, 4);
        if (this.combat.killMode < 0 || this.combat.killMode > 2) {
            this.combat.killMode = this.combat.aimAtTarget ? 0 : 1;
        }

        this.combat.cps = Math.clamp(this.combat.cps, 0.5, 20.0);
        this.combat.meleeReach = Math.clamp(this.combat.meleeReach, 1.5, 3.0);
        if (this.antiAfk == null) {
            this.antiAfk = var1.antiAfk;
        }

        this.antiAfk.yawRange = Math.clamp(this.antiAfk.yawRange, 0.0, 10.0);
        this.antiAfk.pitchRange = Math.clamp(this.antiAfk.pitchRange, 0.0, 10.0);
        this.antiAfk.minIntervalTicks = Math.clamp((long)this.antiAfk.minIntervalTicks, 10, 400);
        this.antiAfk.maxIntervalTicks = Math.clamp((long)this.antiAfk.maxIntervalTicks, this.antiAfk.minIntervalTicks, 800);
        this.combat.clicksPerUse = Math.clamp((long)this.combat.clicksPerUse, 1, 5);
        this.combat.clickGapTicks = Math.clamp((long)this.combat.clickGapTicks, 2, 40);
        this.combat.radius = Math.clamp(this.combat.radius, 1.0, 16.0);
        this.combat.abilityCooldownTicks = Math.max(5, this.combat.abilityCooldownTicks);
        this.combat.clearConfirmTicks = Math.max(1, this.combat.clearConfirmTicks);
        this.combat.maxActivations = Math.max(1, this.combat.maxActivations);
        this.combat.timeoutTicks = Math.max(40, this.combat.timeoutTicks);
        this.safety.maxDriftBlocks = Math.max(0.25, this.safety.maxDriftBlocks);
        this.safety.knockbackRangeBlocks = Math.clamp(this.safety.knockbackRangeBlocks, 1.0, 6.0);
        this.safety.minHealth = Math.max(0.0, this.safety.minHealth);
    }

    static void sanitize(ModConfig.Item var0) {
        var0.slot = Math.clamp((long)var0.slot, 1, 9);
        if (var0.nameContains == null) {
            var0.nameContains = "";
        }

        if (var0.customDataKey == null) {
            var0.customDataKey = "";
        }

        if (var0.customDataValue == null) {
            var0.customDataValue = "";
        }
    }
}
