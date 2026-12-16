package com.ryclient.fish.config;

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

/** The setting groups of the skills config (fishing, mining, foraging, hunting, combat, rotations...). */
public abstract class ModConfigSections {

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

        String label;

        private Corner(String nullxx) {
            this.label = nullxx;
        }

        public String label() {
            return this.label;
        }

        public ModConfig.Corner next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        static ModConfig.Corner[] $values() {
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

        String label;

        private Effect(String nullxx) {
            this.label = nullxx;
        }

        public String label() {
            return this.label;
        }

        public ModConfig.Effect next() {
            return values()[(this.ordinal() + 1) % values().length];
        }

        static ModConfig.Effect[] $values() {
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
        /** Player nearby: they have to stay that close this many seconds. */
        public int playerSec = 5;
        /** An invisible or vanished player close to you (staff often watch like this). */
        public boolean invisible = true;
        public int invisDist = 10;
        /** Blocks suddenly appearing right around you (boxed in), not regrowing ores/logs. */
        public boolean blocks = true;
        /** A menu opened that the macro didn't open: alert only, doesn't stop anything. */
        public boolean menu = true;
        /** When one goes off: bring the game window to the front. */
        public boolean tabIn = true;
        /** When one goes off: a Windows notification. */
        public boolean notify = true;
        /** Macro guards: hold every macro while the server lags (low TPS, frozen, actions not confirmed). */
        public boolean guardLag = true;
        /** Macro guards: wait a moment after the server moves you before acting again. */
        public boolean guardSettle = true;
        /** Macro guards: let go of movement keys while any menu is open (no walking in menus). */
        public boolean guardMenuKeys = true;
        /** Macro guards: break blocks a bit inside the max reach, so lag never puts a hit out of range. */
        public boolean guardReach = true;
        /** A block that comes straight back after breaking it (refused by the server): leave it alone a minute. */
        public boolean bounce = true;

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
            this.playerSec = Math.clamp((long)this.playerSec, 0, 60);
            this.invisDist = Math.clamp((long)this.invisDist, 2, 32);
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
        /** How it kills: 0 melee (left click), 1 ability while looking at the mob, 2 AOE ability looking straight down. */
        public int mode = 0;
        /** Ability modes: right click once a mob is this close (blocks). */
        public double abilityRange = 8.0;
        /** Ability modes: time between right clicks (ms), to match the ability's cooldown. */
        public int abilityGapMs = 500;
    }

    public static final class Foraging {
        /** Breaking without turning: 0 off, 1 no rotate (server-side aim), 2 nuker (Meteor-style targeting). */
        public int nuke = 0;
        public MeteorOptions meteor = new MeteorOptions();
        /** Nuker on: walk to more trees when nothing is in reach (off: stand still). */
        public boolean nukeMove = false;
        /** No rotate nuker: most the fake aim may turn in one tick, in degrees (0 = no limit). */
        public int nukeTurn = 55;
        /** Nuker: turn the real camera (humanized) onto blocks that take more than a hit, so it looks like legit mining. */
        public boolean nukeLook = true;
        /** Nuker: pause while the server lags (low TPS, frozen, breaks not confirmed) and resume once it's stable. */
        public boolean nukeLagSafe = true;
        public int trees = 0;
        public List<String> blocks = new ArrayList<>();
        public int order = 1;
        public boolean easyWay = true;
        public boolean untilGift = true;
        public boolean lean = true;
        public int range = 96;
        public int minLogs = 4;
        public int smallMax = 40;
        public int largeMin = 120;
        /** Tree sizes by height: small up to this many blocks tall, large from largeTall up, medium in between. */
        public int smallTall = 12;
        public int largeTall = 18;
        public boolean chopSmall = true;
        public boolean chopMedium = true;
        public boolean chopLarge = true;
        public Set<String> kinds = new LinkedHashSet<>(List.of("Fig", "Mangrove"));
        public boolean branchWarp = true;
        /** Warp onto branches for {small, medium, large} trees (by height). */
        public boolean[] branchSizes = {false, true, true};
        /** Turn with the humanized rotations like every other module (off: the old plain capped-speed follow). */
        public boolean humanTurn = true;
        /** A tree that's growing back: go chop another one instead of waiting for it. */
        public boolean leaveRegrowing = true;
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

            this.trees = Math.clamp((long)this.trees, 0, com.ryclient.foraging.TreeKinds.MODES.length - 1);
            this.order = Math.clamp((long)this.order, 0, 2);
            this.range = Math.clamp((long)this.range, 8, 256);
            if (this.branchSizes == null || this.branchSizes.length != 3) {
                this.branchSizes = new boolean[]{false, this.branchWarp, this.branchWarp};
            }
            this.smallTall = Math.clamp((long)this.smallTall, 3, 40);
            this.largeTall = Math.clamp((long)this.largeTall, this.smallTall + 1, 60);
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

    /** Carnival shootout (Misc page). */
    public static final class CarnivalCfg {
        public boolean on = false;
        public int shotDelayMin = 120;
        public int shotDelayMax = 260;
    }

    /** Book combiner (Bazaar page). */
    public static final class Books {
        public boolean auto = true;
        public boolean closeWhenDone = true;
        public int delayMin = 180;
        public int delayMax = 320;
        public java.util.List<String> skip = new java.util.ArrayList<>(java.util.List.of("Sunder", "Pesterminator V"));
    }

    /** Farming macro settings (patterns ported from aether by mizly). */
    public static final class Farming {
        public int pattern = 0;
        public int toggleKey = -1;
        public boolean holdForward = false;
        public boolean mushroomReverse = false;
        public boolean customPitch = false;
        public float pitch = 5f;
        public float pitchHuman = 0.5f;
        public boolean customYaw = false;
        public float yaw = 0f;
        public float yawHuman = 0.5f;
        public int switchDelayMin = 0;
        public int switchDelayMax = 150;
        public boolean detectTool = true;
        public boolean useMousemat = true;
        // failsafes
        public boolean bpsFailsafe = true;
        public float bpsMin = 10f;
        public int bpsWindowSec = 5;
        public int bpsDelaySec = 3;
        public boolean dirtFailsafe = true;
        public int dirtDelaySec = 1;
        public boolean ghostFailsafe = true;
        public int ghostSec = 6;
        public int failsafeRandomMs = 800;
        // pest destroyer
        public boolean pests = false;
        public int pestsAt = 4;
        public boolean pestsAotv = true;
        public int pestTurn = 100;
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

        Item(int var1) {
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

    public static final class MeteorOptions {
        public int mode=1, shape=0, sort=1, range=4, delay=0, limit=1;
        public int up=1, down=1, left=1, right=1, forward=1, back=1;
        public boolean allBlocks=false, lowLoad=true;
        public boolean suitable=false, swing=true;
        public boolean packets=false, rotate=false, outline=true, animate=true;
        public int listMode=0, hue=220, duration=8;
        public String ids="";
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
        /** Ways to reach the next vein (tick boxes). Mining through only ever happens in the Crystal Hollows. */
        public boolean travelWalk = true;
        public boolean travelEther = true;
        public double closerRadius = 4.5;
        public boolean chasePriority = true;
        public boolean sneak = false;
        /** Swap lobbies (warp away and back) when nothing has been mined for hubSwapSec: fresh blocks, e.g. wheat. */
        /** Excavator macro: ticks between clicks, or no delay at all. */
        public int excavatorDelay = 5;
        public boolean excavatorNoDelay = false;
        public boolean hubSwap = false;
        public int hubSwapSec = 15;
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
        /** Custom blocks marked "Instamine": never waited on, mined in a left-right snake. */
        public List<String> instaBlocks = new ArrayList<>();
        public boolean instaWalk = true;
        /** Old Blatant marks (now plain Instamine); moved into instaBlocks by the Custom list page. */
        public List<String> blatantBlocks = new ArrayList<>();
        /** Strafe along a row of target blocks (normal blocks), like walking a strip. */
        public boolean rowStrafe = true;
        /** Breaking without turning: 0 off, 1 no rotate (server-side aim), 2 nuker (Meteor-style targeting). */
        public int nuke = 0;
        public MeteorOptions meteor = new MeteorOptions();
        /** Nuker on: walk/teleport to more blocks when nothing is in reach (off: stand still). */
        public boolean nukeMove = false;
        /** No rotate nuker: most the fake aim may turn in one tick, in degrees (0 = no limit). */
        public int nukeTurn = 55;
        /** Nuker: turn the real camera (humanized) onto blocks that take more than a hit, so it looks like legit mining. */
        public boolean nukeLook = true;
        /** Nuker: pause while the server lags (low TPS, frozen, breaks not confirmed) and resume once it's stable. */
        public boolean nukeLagSafe = true;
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
        /** Rotation multiplier for etherwarp aiming (sneak + right-click), separate from everything else. */
        public int etherSpeed = 100;
        /** Rotation multiplier for AOTV teleport aiming (plain right-click), separate from etherwarp. */
        public int aotvSpeed = 100;
        /** AOTV pathfinder right-clicks per second. */
        public double aotvCps = 20.0;
        /** 1 once the old 8 cps default was moved up to 12. */
        public int aotvCpsVersion = 3;
        /** How much each click gap can vary, in percent of the average gap. */
        public int aotvCpsRandom = 10;
        /** /h goto only flies when the target is at least this many blocks away. */
        public int airMinBlocks = 40;
        public int maxSpeed = 720;
        /** 1 once the old 450 deg/s max speed default was raised to 720. */
        public int maxSpeedV = 0;
        public int curve = 100;
        public int jitter = 100;
        public int overshootChance = 25;
        /** How human every module's turning looks, in percent: scales curve, wobble and overshoot together. */
        public int humanity = 100;
        /** Without self-learning (or before it has learned you): a 90 degree turn takes about this long, in ms. */
        public int baseTurnMs = 590;
        /** How much the camera's speed is smoothed frame to frame, in percent (0 = none). */
        public int smooth = 50;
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
    }}
