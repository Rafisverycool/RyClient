package com.altarmacro.fish.config;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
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


import com.altarmacro.fish.AutoFishClient;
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

public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("skyblock_autofish.json");
    private static ModConfig current = new ModConfig();
    private static boolean loadFailed;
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
    public ModConfig.Mining mining = new ModConfig.Mining();
    public ModConfig.Foraging forage = new ModConfig.Foraging();
    public ModConfig.Failsafe failsafe = new ModConfig.Failsafe();
    public ModConfig.Hunting hunt = new ModConfig.Hunting();
    public ModConfig.Catching katch = new ModConfig.Catching();
    public ModConfig.Fighting fight = new ModConfig.Fighting();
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

    private void sanitize() {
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

        if (this.rotation.profiles == null) {
            this.rotation.profiles = new HashMap<>();
        }

        if (this.forage == null) {
            this.forage = new ModConfig.Foraging();
        }

        this.forage.sanitize();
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

        this.mining.mode = Math.clamp((long)this.mining.mode, 0, 3);
        this.mining.pickaxeSlot = Math.clamp((long)this.mining.pickaxeSlot, 0, 8);
        this.mining.weaponSlot = Math.clamp((long)this.mining.weaponSlot, 0, 8);
        this.mining.waypointOpacity = Math.clamp((long)this.mining.waypointOpacity, 0, 100);
        this.mining.waypointBorder = Math.clamp((long)this.mining.waypointBorder, 0, 100);
        this.mining.scanRange = Math.clamp((long)this.mining.scanRange, 8, 48);
        this.mining.giveUpSec = Math.clamp((long)this.mining.giveUpSec, 3, 60);
        this.rotation.speed = Math.clamp((long)this.rotation.speed, 20, 300);
        this.rotation.fishSpeed = Math.clamp((long)this.rotation.fishSpeed, 20, 300);
        if (this.rotation.maxSpeed <= 0) {
            this.rotation.maxSpeed = 450;
        }

        this.rotation.maxSpeed = Math.clamp((long)this.rotation.maxSpeed, 120, 1500);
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

    private static void sanitize(ModConfig.Item var0) {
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

    public static final class AntiAfk {
        public boolean enabled = true;
        public double yawRange = 2.0;
        public double pitchRange = 1.5;
        public int minIntervalTicks = 30;
        public int maxIntervalTicks = 90;
    }

    public static final class Bite {
        public boolean useBitingFlag = true;
        public boolean useSound = true;
        public List<String> soundIds = new ArrayList<>(List.of("minecraft:entity.fishing_bobber.splash"));
        public double soundRadius = 1.5;
        public boolean useMotion = true;
        public double motionThreshold = 0.2;
        public boolean useMarker = true;
        public String markerText = "!";
        public double markerRange = 3.0;
        public double markerExtraHeight = 5.0;
        public int signalsNeeded = 2;
        public int settleTicks = 30;
        public int mode = 0;

        public boolean marker() {
            return this.mode == 0 ? this.useMarker : this.mode == 1;
        }

        public boolean flag() {
            return this.mode == 0 ? this.useBitingFlag : this.mode == 2;
        }

        public boolean sound() {
            return this.mode == 0 ? this.useSound : this.mode == 3;
        }

        public boolean motion() {
            return this.mode == 0 ? this.useMotion : this.mode == 4;
        }

        public int needed() {
            return this.mode == 0 ? this.signalsNeeded : 1;
        }
    }

    public static final class CatchTarget {
        public String name = "";
        public int method = 0;
        public boolean on = true;

        public CatchTarget() {
        }

        public CatchTarget(String var1, int var2) {
            this.name = var1;
            this.method = var2;
        }
    }

    public static final class Catching {
        public List<ModConfig.CatchTarget> targets = new ArrayList<>();
        public int range = 32;
        public int weaponSlot = 0;
        public double reach = 3.0;
        public double lassoRange = 8.0;
        public int cps = 8;
        public int reelWait = 8;
        public boolean autoReel = false;
        public int key = -1;
        public int turnSpeed = 100;
        public boolean blatant = false;
    }

    public static final class Combat {
        public boolean enabled = true;
        public double radius = 6.0;
        public boolean lookStraightDown = true;
        public boolean sweepWhileWaiting = true;
        public int abilityCooldownTicks = 20;
        public int clearConfirmTicks = 10;
        public int maxActivations = 10;
        public int timeoutTicks = 300;
        public List<String> extraEntityTypes = new ArrayList<>();
        public List<String> extraNameContains = new ArrayList<>();
        public List<String> ignoredEntityTypes = new ArrayList<>();
        public boolean aimAtTarget = false;
        public boolean onlyOwnCatches = false;
        public int clicksPerUse = 1;
        public int clickGapTicks = 9;
        public int killMode = -1;
        public double cps = 1.0;
        public double meleeReach = 2.9;
    }

    public static enum Corner {
        TOP_LEFT("Top left"),
        TOP_RIGHT("Top right"),
        BOTTOM_RIGHT("Bottom right"),
        BOTTOM_LEFT("Bottom left"),
        CUSTOM("Custom");

        private final String label;

        private Corner(String nullxx) {
            this.label = nullxx;
        }

        public String label() {
            return this.label;
        }

        public ModConfig.Corner next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        private static ModConfig.Corner[] $values() {
            return new ModConfig.Corner[]{TOP_LEFT, TOP_RIGHT, BOTTOM_RIGHT, BOTTOM_LEFT, CUSTOM};
        }
    }

    public static enum Effect {
        PLING("Pling"),
        BELL("Bell"),
        CHIME("Chime"),
        XP_ORB("XP orb"),
        CLICK("Click"),
        LEVEL_UP("Level up"),
        DING("Arrow ding"),
        CHURCH_BELL("Church bell"),
        ANVIL("Anvil"),
        FANFARE("Fanfare"),
        THUNDER("Thunder"),
        RAID_HORN("Raid horn");

        private final String label;

        private Effect(String nullxx) {
            this.label = nullxx;
        }

        public String label() {
            return this.label;
        }

        public ModConfig.Effect next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        private static ModConfig.Effect[] $values() {
            return new ModConfig.Effect[]{PLING, BELL, CHIME, XP_ORB, CLICK, LEVEL_UP, DING, CHURCH_BELL, ANVIL, FANFARE, THUNDER, RAID_HORN};
        }
    }

    public static final class Failsafe {
        public boolean death = true;
        public boolean restart = true;
        public boolean emptyHand = true;
        public int health = 0;
        public boolean inventory = false;
        public int stuckSec = 300;
        public Integer stuckMin;
        public boolean rotation = true;
        public boolean teleport = true;
        public int hours = 0;
        public boolean messages = true;
        public boolean sound = true;
        public int then = 0;
        public boolean velocity = true;
        public double velocityMin = 0.5;
        public boolean slot = true;
        public boolean words = true;
        public String wordList = "macro, macroing, macroer, bot, botting, cheat, cheater, cheating, hack, hacker, hacking, report, wdr";
        public boolean inside = true;
        public boolean players = false;
        public int playerDist = 3;
        public String playerWhitelist = "";
        public boolean flash = true;

        void sanitize() {
            this.health = Math.clamp((long)this.health, 0, 90);
            if (this.stuckMin != null) {
                this.stuckSec = this.stuckMin * 60;
            }

            this.stuckMin = null;
            this.stuckSec = Math.clamp((long)this.stuckSec, 0, 600);
            this.hours = Math.clamp((long)this.hours, 0, 24);
            this.then = Math.clamp((long)this.then, 0, 2);
            this.velocityMin = Math.clamp(this.velocityMin, 0.1, 5.0);
            this.playerDist = Math.clamp((long)this.playerDist, 1, 10);
            if (this.wordList == null) {
                this.wordList = "";
            }

            if (this.playerWhitelist == null) {
                this.playerWhitelist = "";
            }
        }
    }

    public static final class Fighting {
        public int range = 16;
        public int leash = 24;
        public boolean useLeash = false;
        public double reach = 3.0;
        public int cps = 8;
        public int weaponSlot = 0;
        public boolean walk = true;
        public boolean hostileOnly = true;
        public boolean players = false;
        public String names = "";
        public String ignore = "";
        public int key = -1;
        public int turnSpeed = 100;
        public boolean blatant = false;
    }

    public static final class Foraging {
        public int trees = 0;
        public List<String> blocks = new ArrayList<>();
        public int order = 1;
        public boolean easyWay = true;
        public boolean untilGift = true;
        public boolean lean = true;
        public int range = 24;
        public int minLogs = 4;
        public int smallMax = 40;
        public int largeMin = 120;
        public boolean chopSmall = true;
        public boolean chopMedium = true;
        public boolean chopLarge = true;
        public Set<String> kinds = new LinkedHashSet<>(List.of("Fig", "Mangrove"));
        public boolean branchWarp = true;
        public int preferOpen = 100;
        public int maxHeight = 0;
        public int giveUpSec = 20;
        public boolean reclick = true;
        public boolean jump = true;
        public int tries = 3;
        public boolean throwAxe = true;
        public boolean throwEarly = false;
        public int throwLeft = 5;
        public int throwRange = 12;
        public int throwCooldownMs = 1000;
        public int throwTurnMs = 500;
        public int throwTries = 3;
        public boolean chopMoving = true;
        public int turnSpeed = 100;
        public boolean autoAxe = true;
        public int stopAfterMin = 0;
        public Map<String, ModConfig.Route> routes = new LinkedHashMap<>();
        public String route = "";
        public boolean showRoute = true;
        public boolean routeEdit = true;
        public int routeRange = 12;
        public boolean ignoreRoute = false;
        public int treeMode = 1;
        public Boolean useTreeLists;
        public List<ModConfig.TreeMark> treeMarks = new ArrayList<>();
        public boolean treeOutline = true;

        void sanitize() {
            if (this.blocks == null) {
                this.blocks = new ArrayList<>();
            }

            this.trees = Math.clamp((long)this.trees, 0, 3);
            this.order = Math.clamp((long)this.order, 0, 2);
            this.range = Math.clamp((long)this.range, 8, 48);
            this.minLogs = Math.clamp((long)this.minLogs, 1, 50);
            if (this.kinds == null) {
                this.kinds = new LinkedHashSet<>(List.of("Fig", "Mangrove"));
            }

            this.smallMax = Math.clamp((long)this.smallMax, 5, 400);
            this.largeMin = Math.clamp((long)this.largeMin, this.smallMax + 1, 1500);
            this.maxHeight = Math.clamp((long)this.maxHeight, 0, 40);
            this.giveUpSec = Math.clamp((long)this.giveUpSec, 3, 60);
            this.tries = Math.clamp((long)this.tries, 1, 20);
            this.throwRange = Math.clamp((long)this.throwRange, 5, 30);
            this.throwLeft = Math.clamp((long)this.throwLeft, 0, 50);
            this.throwTurnMs = Math.clamp((long)this.throwTurnMs, 100, 1500);
            this.throwCooldownMs = Math.clamp((long)this.throwCooldownMs, 250, 5000);
            this.throwTries = Math.clamp((long)this.throwTries, 1, 10);
            this.turnSpeed = Math.clamp((long)this.turnSpeed, 20, 300);
            this.stopAfterMin = Math.clamp((long)this.stopAfterMin, 0, 600);
            this.routeRange = Math.clamp((long)this.routeRange, 4, 32);
            if (this.routes == null) {
                this.routes = new LinkedHashMap<>();
            }

            this.routes.values().removeIf(var0 -> var0 == null || var0.steps == null);
            if (this.route == null) {
                this.route = "";
            }

            if (this.treeMarks == null) {
                this.treeMarks = new ArrayList<>();
            }

            this.treeMarks.removeIf(Objects::isNull);
            if (this.useTreeLists != null) {
                boolean var1 = this.treeMarks.isEmpty() || this.treeMarks.stream().anyMatch(var0 -> !var0.black);
                if (var1) {
                    this.treeMarks.removeIf(var0 -> var0.black);
                }

                this.treeMode = !this.useTreeLists ? 0 : (var1 ? 1 : 2);
                this.useTreeLists = null;
            }

            this.treeMode = Math.clamp((long)this.treeMode, 0, 2);
        }
    }

    public static final class Hud {
        public ModConfig.Corner corner = ModConfig.Corner.TOP_LEFT;
        public double customX = 0.0;
        public double customY = 0.0;
        public int opacityPercent = 80;
        public boolean compact = false;
        public boolean showProgress = true;
        public boolean showHealth = true;
        public boolean showEvents = true;
    }

    public static final class Hunting {
        public int mode = 0;
        public int rewarp = 1;
        public boolean useRoute = false;
        public boolean alwaysCrouched;
        public Map<String, ModConfig.Route> routes = new LinkedHashMap<>();
        public String route = "";
        public boolean showRoute = true;
        public boolean routeEdit = true;
        public int routeRange = 8;
        public int etherRange = 61;
        public int range = 80;
        public int timeoutSec = 6;
        public int key = -1;
        public int turnSpeed = 100;
        public boolean blatant = false;
        public boolean noRotate = false;
        public boolean espOn = true;
        public boolean espOnlyHunting = false;
        public int espColor = 15567098;
        public int espFill = 25;
        public int espBorder = 90;
        public float espWidth = 2.0F;
        public int espRange = 64;
        public boolean espThroughWalls = true;
        public boolean espLabels = false;
        public boolean espTracers = false;
    }

    public static final class Item {
        public int slot = 1;
        public String nameContains = "";
        public String customDataKey = "";
        public String customDataValue = "";

        public Item() {
        }

        private Item(int var1) {
            this.slot = var1;
        }
    }

    public static final class MineProfile {
        public double switchMs = 170.0;
        public double switchSd = 55.0;
        public double b = 95.0;
        public double spread = 0.18;
        public double drift = 0.06;
        public int samples = 0;
    }

    public static final class Mining {
        public int priority = 0;
        public int msbPriority = 0;
        public boolean titanium = true;
        public int priorityTurn = 40;
        public int speed = 100;
        public boolean autoMsb = true;
        public boolean walk = true;
        public boolean moveCloser = false;
        public double closerRadius = 4.5;
        public boolean chasePriority = true;
        public boolean sneak = false;
        public int scanRange = 24;
        public int giveUpSec = 20;
        public boolean reclick = true;
        public boolean precision = false;
        public boolean tickGlide = false;
        public boolean instaFast = true;
        public int glideOffset = 0;
        public Boolean failsafeRotation;
        public Boolean failsafeTeleport;
        public boolean learn = true;
        public int toggleKey = 77;
        public Map<String, ModConfig.MineProfile> profiles = new HashMap<>();
        public int mode = 0;
        public List<String> customBlocks = new ArrayList<>();
        public boolean qolAutoMine = false;
        public List<String> qolBlocks = new ArrayList<>();
        public int qolPreset = 5;
        public boolean qolAutoAbility = false;
        public int qolAbilityMin = 500;
        public int qolAbilityMax = 1500;
        public int pickaxeSlot = 0;
        public int weaponSlot = 1;
        public boolean commSlayers = true;
        public int emissaryX = 42;
        public int emissaryY = 134;
        public int emissaryZ = 22;
        public Map<String, String> commSpots = new HashMap<>();
        public Map<String, ModConfig.Route> routes = new LinkedHashMap<>();
        public String route = "";
        public boolean routeEdit = true;
        public boolean showRoute = true;
        public int waypointColor = 7268264;
        public int waypointOpacity = 20;
        public int waypointBorder = 70;
    }

    public static final class Profile {
        public double b = 115.0;
        public double peakAt = 0.5;
        public double overshootRate = 0.25;
        public double overshootSize = 0.04;
        public double curve = 0.05;
        public int samples = 0;
    }

    public static final class Rotation {
        public int speed = 100;
        public int fishSpeed = 100;
        public int maxSpeed = 450;
        public int curve = 100;
        public int jitter = 100;
        public int overshootChance = 25;
        public boolean reaction = true;
        public int smoothing = 100;
        public boolean walkSprint = true;
        public boolean sprintJump = false;
        public boolean walkAotv = false;
        public int fallHeight = 10;
        public boolean blatant = false;
        public int curveShape = 0;
        public boolean etherTravel = false;
        public boolean dynamicTravel = true;
        public int dynamicMin = 12;
        public int warpKey = -1;
        public boolean lobbySwap = true;
        public int sneakWait = 6;
        public int sneakTicks = 2;
        public boolean lookAround = false;
        public boolean learn = true;
        public double learnedB = 115.0;
        public int samples = 0;
        public Map<String, ModConfig.Profile> profiles = new HashMap<>();
    }

    public static final class Route {
        public List<ModConfig.RouteStep> steps = new ArrayList<>();
    }

    public static final class RouteStep {
        public String type = "walk";
        public int x;
        public int y;
        public int z;
        public List<String> blocks = new ArrayList<>();

        public RouteStep() {
        }

        public RouteStep(String var1, int var2, int var3, int var4) {
            this.type = var1;
            this.x = var2;
            this.y = var3;
            this.z = var4;
        }
    }

    public static final class Safety {
        public double minHealth = 10.0;
        public double maxDriftBlocks = 1.5;
        public boolean pauseOnFullInventory = true;
        public boolean knockbackCheck = true;
        public double knockbackRangeBlocks = 3.0;
    }

    public static final class Sounds {
        public ModConfig.Effect effect = ModConfig.Effect.PLING;
        public int volumePercent = 100;
        public boolean onToggle = true;
        public boolean onBite = true;
        public boolean onSweep = true;
    }

    public static final class Timing {
        public int castDelayTicks = 20;
        public int castDelayMaxTicks = 26;
        public int slotSwitchDelayTicks = 4;
        public int reelDelayTicks = 2;
        public int reelDelayMaxTicks = 5;
        public int pickupDelayTicks = 20;
        public int castTimeoutTicks = 40;
        public int biteTimeoutTicks = 500;
        public int maxFailuresInRow = 3;
    }

    public static final class TreeMark {
        public int x;
        public int y;
        public int z;
        public boolean black;
        public long[] feet;
    }
}
