package com.ryclient.foraging;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.ryclient.core.Log;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * Remembers the trees it has seen: how many logs each has when it's whole, when it came down, and how long trees take
 * to grow back. A tree that's still growing back can't be damaged, so those are left alone until they're whole again.
 */
final class TreeMemory {
    private TreeMemory() {
    }

    /** Part of its logs a tree needs to count as grown back. */
    static final double WHOLE = 0.93;
    /** The same for a tree whose whole size is only a guess. */
    static final double WHOLE_GUESS = 0.85;
    /** A tree that stays short of logs this long without changing isn't growing: somebody left it half cut. */
    static final long STILL = 60000L;
    static final long STILL_CUT = 240000L;

    static final class Tree {
        int x;
        int y;
        int z;
        /** Most logs it had whole; only sure once {@link #sure}. */
        int full;
        boolean sure;
        transient int last = -1;
        transient long changedAt;
        transient long downAt;
        transient long shortAt;
        transient long notBefore;
        /** Most of it was still there when it supposedly came down. */
        transient boolean stands;
        /** It came down or was growing back since it was last chopped (its logs are new ones). */
        transient boolean regrown;
    }

    private static final class Saved {
        List<Tree> trees = new ArrayList<>();
        long regrowMs;
    }

    private static final Gson GSON = new GsonBuilder().create();
    private static Saved data = new Saved();
    private static boolean dirty;

    /** How long trees take to grow back, learned from watching them (0: not known yet). */
    static long regrowMs() {
        return data.regrowMs;
    }

    /** The tree standing here, remembered from before or new. */
    static Tree at(BlockPos base, double near) {
        Tree t = known(base, near);
        if (t == null) {
            t = new Tree();
            t.x = base.getX();
            t.y = base.getY();
            t.z = base.getZ();
            data.trees.add(t);
        }
        return t;
    }

    static Tree known(BlockPos base) {
        return known(base, 5.0);
    }

    /** The remembered tree less than {@code near} blocks from here. */
    static Tree known(BlockPos base, double near) {
        Tree best = null;
        double d = near;
        for (Tree t : data.trees) {
            double h = Math.hypot(t.x - base.getX(), t.z - base.getZ());
            if (h < d && Math.abs(t.y - base.getY()) <= 14) {
                d = h;
                best = t;
            }
        }
        return best;
    }

    /** Bases of the remembered trees within this many blocks (flat). */
    static java.util.List<BlockPos> near(BlockPos p, int range) {
        java.util.List<BlockPos> out = new ArrayList<>();
        for (Tree t : data.trees) {
            if (Math.hypot(t.x - p.getX(), t.z - p.getZ()) <= range && Math.abs(t.y - p.getY()) <= 30) {
                out.add(new BlockPos(t.x, t.y, t.z));
            }
        }
        return out;
    }

    /** Trees within range that came down and haven't been chopped again since. */
    static int growingNear(BlockPos p, int range) {
        int n = 0;
        for (Tree t : data.trees) {
            n += t.regrown && Math.hypot(t.x - p.getX(), t.z - p.getZ()) <= range ? 1 : 0;
        }
        return n;
    }

    /** Fig trees come in three sizes (about 100, 195 and 250+ logs): a whole one this tall should have about this many. */
    static int guess(int tall) {
        return tall <= 12 ? 97 : tall <= 16 ? 190 : 250;
    }

    /**
     * Saw this tree with this many logs. Is it whole (worth chopping now)?
     *
     * @param guess logs a tree like this usually has, 0 when there's nothing to go by
     */
    static boolean see(Tree t, int logs, int guess, long now) {
        if (logs != t.last) {
            t.last = logs;
            t.changedAt = now;
            t.stands = false;
        }
        if (logs > t.full) {
            t.full = logs;
            dirty |= t.sure;
        }
        boolean whole = t.sure ? logs >= WHOLE * t.full : logs >= WHOLE_GUESS * Math.max(t.full, guess);
        if (t.downAt > 0L && now - t.downAt >= 20000L) {
            if (!whole) {
                t.shortAt = now;
            } else {
                if (t.shortAt > 0L && now - t.shortAt <= 30000L) {
                    long took = (now + t.shortAt) / 2L - t.downAt;
                    if (took >= 10000L && took <= 600000L) {
                        data.regrowMs = data.regrowMs == 0L ? took : (data.regrowMs * 7L + took * 3L) / 10L;
                        dirty = true;
                        Log.log("trees", "tree at %d,%d,%d grew back in about %d s (usually %d s)", t.x, t.y, t.z, took / 1000L, data.regrowMs / 1000L);
                    }
                }
                t.downAt = 0L;
                t.shortAt = 0L;
            }
        }
        if (now < t.notBefore) {
            return false;
        }
        return whole || now - t.changedAt >= (t.regrown && !t.stands ? STILL_CUT : STILL);
    }

    /** It came down: leave it alone until it has had time to grow back. */
    static void down(Tree t, int standing, long now) {
        if (t != null) {
            // (mostly still there: the message was about someone else's tree. Then it only has to stay as it is for a bit)
            t.stands = standing >= 0.4 * t.full;
            t.last = standing;
            t.changedAt = now;
            t.downAt = now;
            t.shortAt = 0L;
            t.regrown = true;
            t.notBefore = now + Math.max(20000L, data.regrowMs * 7L / 10L);
        }
    }

    /** The game says it's growing back, however whole it looked. */
    static void growing(Tree t, long now) {
        if (t != null) {
            t.regrown = true;
            t.notBefore = Math.max(t.notBefore, now + 15000L);
            t.changedAt = now;
        }
    }

    /** Its first log broke, so it isn't growing: the logs it had are what it has whole (unless it was half cut). */
    static void begun(Tree t, int logs, int guess) {
        if (t != null) {
            t.regrown = false;
            t.downAt = 0L;
            if (logs >= 0.8 * Math.max(t.full, guess)) {
                dirty |= !t.sure || t.full != logs;
                t.full = logs;
                t.sure = true;
            }
        }
    }

    /** Another world or lobby: the same trees, but not when they came down there. */
    static void newWorld() {
        for (Tree t : data.trees) {
            t.last = -1;
            t.changedAt = 0L;
            t.downAt = 0L;
            t.shortAt = 0L;
            t.notBefore = 0L;
            t.regrown = false;
        }
    }

    static void load(Path file) {
        data = new Saved();
        dirty = false;
        try {
            if (Files.exists(file)) {
                Saved s = GSON.fromJson(Files.readString(file), Saved.class);
                if (s != null && s.trees != null) {
                    s.trees.removeIf(t -> t == null);
                    for (Tree t : s.trees) {
                        t.last = -1;
                    }
                    data = s;
                }
            }
        } catch (Exception e) {
            Log.log("trees", "couldn't read %s: %s", file, e);
        }
    }

    static void save(Path file) {
        if (!dirty) {
            return;
        }
        dirty = false;
        Saved s = new Saved();
        s.regrowMs = data.regrowMs;
        for (Tree t : data.trees) {
            if (t.sure) {
                s.trees.add(t);
            }
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(s));
        } catch (Exception e) {
            Log.log("trees", "couldn't save %s: %s", file, e);
        }
    }
}
