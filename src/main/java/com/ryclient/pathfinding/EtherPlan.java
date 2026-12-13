package com.ryclient.pathfinding;

import com.ryclient.RyClient;
import com.ryclient.hunting.HuntLandingMemory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Etherwarp planning. */
public final class EtherPlan {
    static final Set<String> MODERN = Set.of(
        "hub", "dwarven mines", "gold mine", "the park", "park", "spider's den", "spider den", "the end", "end", "the farming islands", "the barn", "galatea"
    );
    static final Map<BlockPos, Long> DEAD = new ConcurrentHashMap<>();
    static final int WORKERS = Math.clamp((long)(Runtime.getRuntime().availableProcessors() - 2), 1, 16);
    static final ForkJoinPool POOL = new ForkJoinPool(WORKERS, pool -> {
        ForkJoinWorkerThread worker = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
        worker.setName("RyClient route " + worker.threadId());
        worker.setPriority(4);
        return worker;
    }, null, false);
    static final double[] FACE_OFFSETS = new double[]{0.0, -0.27, 0.27, -0.44, 0.44};
    static final double[] AIM_OFFSETS = new double[]{0.0, -0.1, 0.1, -0.3, 0.3};

    private EtherPlan() {
    }

    public record NextAim(BlockPos block, float[] angles) {
        public static EtherPlan.NextAim from(BlockGetter world, Vec3 eye, BlockPos target, double range, float[] planned, boolean prediction) {
            if (planned != null
                && target.equals(
                    prediction ? EtherRay.predict(world, eye, planned[0], planned[1], range) : EtherRay.cast(world, null, eye, planned[0], planned[1], range)
                )) {
                return new EtherPlan.NextAim(target, planned);
            } else {
                float[] direction = EtherAim.hopAim(world, eye, target, range, prediction);
                return direction == null ? null : new EtherPlan.NextAim(target, direction);
            }
        }

        public boolean valid(BlockGetter world, Entity player, Vec3 eye, BlockPos target, double range) {
            return this.block.equals(target)
                && target.equals(EtherRay.predict(world, eye, this.angles[0], this.angles[1], range))
                && EtherRay.clearUseRay(player, eye, this.angles[0], this.angles[1]);
        }
    }

    public static final class Search {
        final BlockGetter level;
        final Entity who;
        final BlockPos goal;
        final double range;
        final double eyeH;
        final double goalR;
        final Vec3 startEye;
        final PriorityQueue<EtherPlan.Search.Node> open = new PriorityQueue<>((var0, var1x) -> Double.compare(var0.f, var1x.f));
        final Map<BlockPos, BlockPos> from = new HashMap<>();
        final Map<BlockPos, Integer> hops = new HashMap<>();
        int expanded;
        volatile boolean done;
        volatile boolean cancelled;
        volatile List<BlockPos> result;
        volatile Map<BlockPos, float[]> aims = Map.of();
        volatile boolean ready;
        volatile double tookMs;
        volatile Future<?> job;
        BlockPos closest;
        double closestD = Double.MAX_VALUE;
        static final BlockPos START = new BlockPos(-1073741824, 0, 0);
        static final int MAX_NODES = 80;
        public HuntLandingMemory.Tips landingTips = HuntLandingMemory.Tips.EMPTY;
        boolean surface;
        boolean usePrediction;
        final List<AABB> entities;
        static final double CLICK_REACH = 3.0;
        List<BlockPos> ends;
        static final float[] PITCHES;
        static final float[] SHORT_SEARCH_YAWS = new float[]{0.0F, -7.0F, 7.0F, -16.0F, 16.0F, -28.0F, 28.0F};
        static final float[] SHORT_SEARCH_PITCHES = new float[]{3.0F, 5.0F, 8.0F, 12.0F, 18.0F, 25.0F, -4.0F, -9.0F, -16.0F, 35.0F};

        public String stats() {
            return String.format(Locale.ROOT, "%.0f ms, %d nodes", this.tookMs, this.expanded);
        }

        public EtherPlan.Search withEnds(List<BlockPos> spots) {
            List<BlockPos> list = new ArrayList<>();
            list.add(this.goal);

            for (BlockPos spot : spots) {
                if (!spot.equals(this.goal) && list.size() < 24) {
                    list.add(spot);
                }
            }

            this.ends = list;
            return this;
        }

        public EtherPlan.Search withEtherwarpPrediction() {
            this.usePrediction = true;
            return this;
        }

        boolean canLand(BlockPos block) {
            return (this.usePrediction ? EtherwarpPrediction.canLand(this.level, block) : EtherRay.landing(this.level, block)) && !this.occupied(block);
        }

        BlockPos sample(Vec3 eye, float yaw, float pitch) {
            BlockPos hit = this.usePrediction
                ? EtherRay.predict(this.level, eye, yaw, pitch, this.range)
                : EtherRay.cast(this.level, this.who, eye, yaw, pitch, this.range);
            return hit != null && !this.occupied(hit) && !this.entityCatchesClick(eye, yaw, pitch) ? hit : null;
        }

        static List<AABB> entityBoxes(ClientLevel world, Vec3 from, BlockPos to, double range) {
            AABB area = new AABB(from, Vec3.atCenterOf(to)).inflate(range + 3.0);
            return world.getEntities((Entity)null, area, entity -> entity.isPickable() && !entity.isSpectator() && !(entity instanceof LocalPlayer))
                .stream()
                .map(entity -> entity.getBoundingBox().inflate(0.1))
                .toList();
        }

        boolean occupied(BlockPos block) {
            if (!this.entities.isEmpty() && !block.equals(this.goal)) {
                AABB body = new AABB(block.getX(), block.getY() + 1, block.getZ(), block.getX() + 1, block.getY() + 3, block.getZ() + 1);

                for (AABB box : this.entities) {
                    if (box.intersects(body)) {
                        return true;
                    }
                }

                return false;
            } else {
                return false;
            }
        }

        boolean entityCatchesClick(Vec3 eye, float yaw, float pitch) {
            if (this.entities.isEmpty()) {
                return false;
            } else {
                Vec3 end = eye.add(EtherRay.dir(yaw, pitch).scale(3.0));

                for (AABB box : this.entities) {
                    if (box.contains(eye) || box.clip(eye, end).isPresent()) {
                        return true;
                    }
                }

                return false;
            }
        }

        public Search(BlockGetter var1, Entity var2, Vec3 var3, BlockPos var4, double var5, double var7) {
            this(var1, var2, var3, var4, var5, var7, 0.0);
        }

        public Search(BlockGetter var1, Entity var2, Vec3 var3, BlockPos var4, double var5, double var7, double var9) {
            this.goalR = var9;
            this.level = (BlockGetter)(var1 instanceof ClientLevel world ? new WarpTerrain(world, BlockPos.containing(var3), var4, var5) : var1);
            this.entities = var1 instanceof ClientLevel worldx ? entityBoxes(worldx, var3, var4, var5) : List.of();
            this.who = null;
            this.goal = var4;
            this.range = var5;
            this.eyeH = var7;
            this.startEye = var3.add(0.0, var7, 0.0);
            this.hops.put(START, 0);
            this.open.add(new EtherPlan.Search.Node(START, 0, this.h(this.startEye)));
        }

        double h(Vec3 var1) {
            return Math.max(0.0, (var1.distanceTo(Vec3.atCenterOf(this.goal)) - 1.0) / this.range) * 1.45;
        }

        Vec3 eyeOf(BlockPos var1) {
            return var1 == START ? this.startEye : EtherRay.eyeOn(var1, this.eyeH);
        }

        public boolean startsNear(Vec3 feet, double crouchedEyeHeight) {
            return Math.abs(this.eyeH - crouchedEyeHeight) < 0.01 && this.startEye.distanceToSqr(feet.add(0.0, crouchedEyeHeight, 0.0)) <= 0.09;
        }

        public List<BlockPos> result() {
            return this.result;
        }

        public List<BlockPos> partial() {
            return this.closest == null ? null : this.rebuild(this.closest);
        }

        public Map<BlockPos, float[]> aims() {
            return this.aims;
        }

        public boolean poll() {
            if (this.ready) {
                return true;
            } else if (this.job == null) {
                this.job = EtherPlan.POOL.submit(() -> {
                    long started = System.nanoTime();

                    try {
                        while (!this.cancelled && !this.step(40.0)) {
                        }

                        List<BlockPos> path = this.result;
                        if (path != null && !this.cancelled) {
                            this.aims = this.aimPath(path);
                        }
                    } catch (RuntimeException var4) {
                        RyClient.LOGGER.warn("Etherwarp route search failed", var4);
                        this.done = true;
                    }

                    this.tookMs = (System.nanoTime() - started) / 1000000.0;
                    this.ready = true;
                });
                return false;
            } else {
                return this.ready;
            }
        }

        Map<BlockPos, float[]> aimPath(List<BlockPos> path) {
            Map<BlockPos, float[]> found = new ConcurrentHashMap<>();
            IntStream.range(0, path.size()).parallel().forEach(i -> {
                if (!this.cancelled) {
                    Vec3 eye = i == 0 ? this.startEye : EtherRay.eyeOn(path.get(i - 1), this.eyeH);
                    float[] aim = EtherAim.hopAim(this.level, eye, path.get(i), this.range, this.usePrediction);
                    if (aim != null) {
                        found.put(path.get(i), aim);
                    }
                }
            });
            return found;
        }

        public EtherPlan.Search surface() {
            this.surface = true;
            return this;
        }

        boolean open(BlockPos var1) {
            if (this.surface && !var1.equals(this.goal)) {
                MutableBlockPos var2 = new MutableBlockPos();

                for (int var3 = 3; var3 <= 24; var3++) {
                    var2.set(var1.getX(), var1.getY() + var3, var1.getZ());
                    BlockState var4 = this.level.getBlockState(var2);
                    if (!(var4.getBlock() instanceof LeavesBlock) && !var4.getCollisionShape(this.level, var2).isEmpty()) {
                        return false;
                    }
                }

                return true;
            } else {
                return true;
            }
        }

        public void cancel() {
            this.cancelled = true;
        }

        public synchronized boolean step(double var1) {
            if (this.done) {
                return true;
            } else {
                long var3 = System.nanoTime() + (long)(var1 * 1000000.0);

                while (!this.cancelled && !this.open.isEmpty() && System.nanoTime() < var3) {
                    EtherPlan.Search.Node var5 = this.open.poll();
                    if (var5.hops <= this.hops.getOrDefault(var5.b, Integer.MAX_VALUE)) {
                        if (++this.expanded <= 80) {
                            if (var5.b.equals(this.goal)) {
                                this.result = this.rebuild(this.goal);
                                this.done = true;
                                return true;
                            }

                            Vec3 var6 = this.eyeOf(var5.b);
                            List<BlockPos> endList = this.ends();
                            boolean fromStart = var5.b.equals(START);
                            int endIndex = IntStream.range(0, endList.size())
                                .parallel()
                                .filter(
                                    i -> !this.cancelled
                                        && (!fromStart || !this.landingTips.blocked().contains(endList.get(i)))
                                        && this.aimable(var6, endList.get(i))
                                )
                                .findFirst()
                                .orElse(-1);
                            if (endIndex >= 0) {
                                BlockPos var8 = endList.get(endIndex);
                                this.from.put(var8, var5.b);
                                this.result = this.rebuild(var8);
                                this.done = true;
                                return true;
                            }

                            if (this.usePrediction && var5.b.equals(START) && this.tryTwoHops(var6)) {
                                return true;
                            }

                            List<BlockPos> var15 = this.reachable(var6);
                            if (this.goalR > 0.0) {
                                BlockPos var16 = null;
                                double var9 = this.goalR + 1.0E-6;

                                for (BlockPos var12 : var15) {
                                    double var13 = Math.sqrt(var12.distSqr(this.goal));
                                    if (var13 <= var9) {
                                        var9 = var13;
                                        var16 = var12;
                                    }
                                }

                                if (var16 != null) {
                                    this.from.put(var16, var5.b);
                                    this.result = this.rebuild(var16);
                                    this.done = true;
                                    return true;
                                }
                            }

                            for (BlockPos var18 : var15) {
                                int var10 = var5.hops + 1;
                                if (var10 < this.hops.getOrDefault(var18, Integer.MAX_VALUE)) {
                                    this.hops.put(var18, var10);
                                    this.from.put(var18, var5.b);
                                    Vec3 var19 = EtherRay.eyeOn(var18, this.eyeH);
                                    double var20 = var19.distanceTo(Vec3.atCenterOf(this.goal));
                                    if (var20 < this.closestD) {
                                        this.closestD = var20;
                                        this.closest = var18;
                                    }

                                    this.open.add(new EtherPlan.Search.Node(var18, var10, var10 + this.h(var19) + var20 * 1.0E-4));
                                }
                            }
                            continue;
                        }
                        break;
                    }
                }

                if (this.open.isEmpty() || this.expanded > 80) {
                    this.done = true;
                }

                return this.done;
            }
        }

        List<BlockPos> ends() {
            if (this.ends != null) {
                return this.ends;
            } else {
                ArrayList var1 = new ArrayList();
                var1.add(this.goal);
                int var2 = (int)Math.floor(this.goalR);
                if (var2 > 0) {
                    ArrayList<BlockPos> cube = new ArrayList<>();

                    for (BlockPos var5 : BlockPos.betweenClosed(this.goal.offset(-var2, -var2, -var2), this.goal.offset(var2, var2, var2))) {
                        if (!var5.equals(this.goal) && Math.sqrt(var5.distSqr(this.goal)) <= this.goalR) {
                            cube.add(var5.immutable());
                        }
                    }

                    ArrayList<BlockPos> var3 = new ArrayList<>(cube.parallelStream().filter(pos -> this.canLand(pos) && this.open(pos)).toList());
                    var3.sort(Comparator.comparingDouble(var1x -> var1x.distSqr(this.goal)));
                    var1.addAll(var3.subList(0, Math.min(23, var3.size())));
                }

                return this.ends = var1;
            }
        }

        boolean aimable(Vec3 eye, BlockPos block) {
            if (this.occupied(block)) {
                return false;
            } else {
                float[] aim = EtherAim.faceAim(this.level, this.who, eye, block, this.range, this.usePrediction);
                return aim != null && !this.entityCatchesClick(eye, aim[0], aim[1]);
            }
        }

        List<BlockPos> rebuild(BlockPos var1) {
            ArrayList var2 = new ArrayList();
            BlockPos var3 = var1;

            while (var3 != null && var3 != START && var2.size() < 64) {
                var2.add(var3);
                var3 = this.from.get(var3);
            }

            Collections.reverse(var2);
            return var2;
        }

        boolean tryTwoHops(Vec3 eye) {
            Vec3 target = Vec3.atCenterOf(this.goal);
            if (eye.distanceTo(target) > this.range * 2.0 + this.goalR + 2.0) {
                return false;
            } else {
                float heading = EtherRay.angles(eye, target)[0];
                BlockPos start = BlockPos.containing(eye.add(0.0, -this.eyeH - 1.0, 0.0));
                int pitches = SHORT_SEARCH_PITCHES.length;
                List<BlockPos> rays = IntStream.range(0, SHORT_SEARCH_YAWS.length * pitches)
                    .parallel()
                    .mapToObj(i -> this.cancelled ? null : this.sample(eye, heading + SHORT_SEARCH_YAWS[i / pitches], SHORT_SEARCH_PITCHES[i % pitches]))
                    .toList();
                if (this.cancelled) {
                    return false;
                } else {
                    HashSet<BlockPos> checked = new HashSet<>();
                    List<BlockPos> hops = new ArrayList<>();

                    for (BlockPos hop : rays) {
                        if (hop != null
                            && checked.add(hop)
                            && hop.distManhattan(start) >= 3
                            && !this.landingTips.blocked().contains(hop)
                            && !EtherRay.isDead(hop)) {
                            hops.add(hop);
                        }
                    }

                    List<BlockPos> endList = this.ends();
                    List<BlockPos> found = IntStream.range(0, hops.size()).parallel().mapToObj(i -> {
                        BlockPos hopx = hops.get(i);
                        if (!this.cancelled && this.open(hopx)) {
                            Vec3 landingEye = EtherRay.eyeOn(hopx, this.eyeH);

                            for (BlockPos end : endList) {
                                if (hopx.equals(end)) {
                                    return List.of(hopx);
                                }

                                if (this.aimable(landingEye, end)) {
                                    return List.of(hopx, end);
                                }
                            }

                            return null;
                        } else {
                            return null;
                        }
                    }).filter(Objects::nonNull).findFirst().orElse(null);
                    if (found != null && !this.cancelled) {
                        this.result = new ArrayList<>(found);
                        this.done = true;
                        return true;
                    } else {
                        return false;
                    }
                }
            }
        }

        List<BlockPos> reachable(Vec3 var1) {
            Map<BlockPos, Double> var2 = new HashMap<>();
            ArrayList<float[]> var3 = new ArrayList<>();
            BlockPos var4 = BlockPos.containing(var1.x, var1.y - this.eyeH - 1.0, var1.z);
            Vec3 goalCenter = Vec3.atCenterOf(this.goal);
            boolean narrow = var1 != this.startEye && Math.hypot(goalCenter.x - var1.x, goalCenter.z - var1.z) > 8.0;
            float heading = EtherRay.angles(var1, goalCenter)[0];

            for (LinkedHashMap<BlockPos, float[]> band : IntStream.range(0, PITCHES.length)
                .parallel()
                .mapToObj(
                    i -> {
                        LinkedHashMap<BlockPos, float[]> samples = new LinkedHashMap<>();
                        if (this.cancelled) {
                            return samples;
                        } else {
                            float pitch = PITCHES[i];
                            float stride = (float)Math.min(45.0, 8.0 / Math.max(0.2, Math.cos(Math.toRadians(pitch))));

                            for (float yaw = -180.0F; yaw < 180.0F; yaw += stride) {
                                float angle = 180.0F + yaw;
                                if (!narrow || !(Math.abs(Mth.wrapDegrees(angle - heading)) > 110.0F)) {
                                    BlockPos hit = this.sample(var1, angle, pitch);
                                    if (hit != null
                                        && !samples.containsKey(hit)
                                        && hit.distManhattan(var4) >= 3
                                        && !EtherRay.isDead(hit)
                                        && (this.usePrediction || this.canLand(hit))
                                        && this.open(hit)) {
                                        double score = EtherRay.eyeOn(hit, this.eyeH).distanceTo(Vec3.atCenterOf(this.goal));
                                        samples.put(hit, new float[]{angle, pitch, (float)score});
                                    }
                                }
                            }

                            return samples;
                        }
                    }
                )
                .toList()) {
                band.forEach((block, sample) -> {
                    if (var2.putIfAbsent(block, EtherRay.eyeOn(block, this.eyeH).distanceTo(Vec3.atCenterOf(this.goal))) == null) {
                        var3.add(sample);
                    }
                });
            }

            var3.sort((var0, var1x) -> Float.compare(var0[2], var1x[2]));
            List<float[]> nudges = new ArrayList<>();

            for (int var17 = 0; var17 < Math.min(8, var3.size()); var17++) {
                float[] var19 = var3.get(var17);

                for (int var20 = -1; var20 <= 1; var20++) {
                    for (int var21 = -1; var21 <= 1; var21++) {
                        if (var20 != 0 || var21 != 0) {
                            nudges.add(new float[]{var19[0] + var20 * 8.0F / 3.0F, Mth.clamp(var19[1] + var21 * 5.0F / 3.0F, -90.0F, 90.0F)});
                        }
                    }
                }
            }

            for (BlockPos var24 : nudges.parallelStream()
                .map(
                    n -> {
                        if (this.cancelled) {
                            return null;
                        } else {
                            BlockPos var24x = this.sample(var1, n[0], n[1]);
                            return var24x != null
                                    && var24x.distManhattan(var4) >= 3
                                    && !EtherRay.isDead(var24x)
                                    && (this.usePrediction || this.canLand(var24x))
                                    && this.open(var24x)
                                ? var24x
                                : null;
                        }
                    }
                )
                .toList()) {
                if (var24 != null) {
                    var2.putIfAbsent(var24, EtherRay.eyeOn(var24, this.eyeH).distanceTo(Vec3.atCenterOf(this.goal)));
                }
            }

            if (var1 == this.startEye) {
                for (BlockPos hint : this.landingTips
                    .hints()
                    .parallelStream()
                    .filter(
                        hintx -> hintx.distManhattan(var4) >= 3
                            && !EtherRay.isDead(hintx)
                            && this.canLand(hintx)
                            && this.open(hintx)
                            && this.aimable(var1, hintx)
                    )
                    .toList()) {
                    var2.put(hint, EtherRay.eyeOn(hint, this.eyeH).distanceTo(Vec3.atCenterOf(this.goal)));
                }

                this.landingTips.blocked().forEach(var2::remove);
            }

            ArrayList<BlockPos> var18 = new ArrayList<>(var2.keySet());
            var18.sort((var1x, var2xx) -> Double.compare(var2.get(var1x), var2.get(var2xx)));
            return (List<BlockPos>)(var18.size() > 24 ? var18.subList(0, 24) : var18);
        }

        static {
            ArrayList var0 = new ArrayList();

            for (float var1 = -70.0F; var1 < -10.0F; var1 += 5.0F) {
                var0.add(var1);
            }

            for (float var5 = -10.0F; var5 < 0.0F; var5 += 2.0F) {
                var0.add(var5);
            }

            for (float var4 : new float[]{0.0F, 0.6F, 1.2F, 1.8F, 2.5F, 3.2F, 4.0F, 5.0F, 6.5F, 8.0F}) {
                var0.add(var4);
            }

            for (float var7 = 10.0F; var7 <= 75.0F; var7 += 5.0F) {
                var0.add(var7);
            }

            PITCHES = new float[var0.size()];

            for (int var8 = 0; var8 < PITCHES.length; var8++) {
                PITCHES[var8] = (Float)var0.get(var8);
            }
        }

        record Node(BlockPos b, int hops, double f) {
        }
    }
}
