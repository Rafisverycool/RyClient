package com.ryclient.foraging;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/**
 * Which kinds of trees the macro chops. Fig and mangrove (Galatea) are the big ones that come down whole; the others
 * (The Park, the hub forest) are ordinary little trees and get their own rules: any size, and only with leaves on them.
 */
public final class TreeKinds {
    private TreeKinds() {
    }

    /** The choices in the menu. The config keeps the number: only add at the end. */
    public static final String[] MODES = {
        "Fig + Mangrove", "Fig", "Mangrove", "Your own list", "Pick a mix",
        "Oak", "Birch", "Spruce", "Dark Oak", "Acacia", "Jungle", "All Park trees", "Every tree"
    };
    public static final int OWN_LIST = 3;
    public static final int MIX = 4;
    private static final int PARK = 11;
    private static final int EVERY = 12;
    private static final List<String> PARK_KINDS = List.of("Birch", "Spruce", "Dark Oak", "Acacia", "Jungle");
    /** An ordinary tree has at least this many logs. */
    private static final int MIN_PLAIN = 4;

    /** The kinds chosen now (empty for your own block list). */
    static List<String> chosen() {
        int m = Forager.cfg().trees;
        return switch (m) {
            case 0 -> List.of("Fig", "Mangrove");
            case OWN_LIST -> List.of();
            case MIX -> new ArrayList<>(Forager.cfg().kinds);
            case PARK -> PARK_KINDS;
            case EVERY -> new ArrayList<>(Forager.KINDS.keySet());
            default -> List.of(MODES[m]);
        };
    }

    /** Block ids to chop. */
    static List<String> blocks() {
        if (Forager.cfg().trees == OWN_LIST) {
            return new ArrayList<>(Forager.cfg().blocks);
        }
        List<String> out = new ArrayList<>();
        for (String k : chosen()) {
            out.addAll(Forager.KINDS.getOrDefault(k, List.of()));
        }
        return out;
    }

    /** Logs a tree needs: your setting, but no more than 4 when ordinary trees are chosen (an oak has about 5). */
    static int minLogs() {
        int set = Forager.cfg().minLogs;
        for (String k : chosen()) {
            if (!big(k)) {
                return Math.min(set, MIN_PLAIN);
            }
        }
        return set;
    }

    private static boolean big(String kind) {
        return kind.equals("Fig") || kind.equals("Mangrove");
    }

    /** An ordinary tree: not fig or mangrove, and not from your own block list. */
    static boolean plain(Set<BlockPos> logs) {
        if (logs.isEmpty() || Forager.cfg().trees == OWN_LIST) {
            return false;
        }
        String id = id(logs.iterator().next());
        return !Forager.FIG.contains(id) && !Forager.MANGROVE.contains(id);
    }

    /** Logs framing a launch pad (slime blocks next to them): not a tree, and the pad throws you across the island. */
    static boolean pad(Set<BlockPos> logs) {
        int low = Integer.MAX_VALUE;
        for (BlockPos b : logs) {
            low = Math.min(low, b.getY());
        }
        for (BlockPos b : logs) {
            if (b.getY() <= low + 4 && byPad(b)) {
                return true;
            }
        }
        return false;
    }

    /** Slime blocks within 3 blocks of this one. */
    static boolean byPad(BlockPos b) {
        for (BlockPos n : BlockPos.betweenClosed(b.offset(-3, -3, -3), b.offset(3, 1, 3))) {
            if (Forager.level.getBlockState(n).is(net.minecraft.world.level.block.Blocks.SLIME_BLOCK)) {
                return true;
            }
        }
        return false;
    }

    private static String id(BlockPos b) {
        Block k = Forager.level.getBlockState(b).getBlock();
        return BuiltInRegistries.BLOCK.getKey(k).toString();
    }

    /** A real tree and not beams of a house: an ordinary one has leaves on it (nether ones don't have any). */
    static boolean real(Set<BlockPos> logs) {
        if (!plain(logs)) {
            return true;
        }
        String id = id(logs.iterator().next());
        if (id.contains("crimson") || id.contains("warped")) {
            return true;
        }
        Set<BlockPos> leaves = new HashSet<>();
        for (BlockPos b : logs) {
            for (BlockPos n : BlockPos.betweenClosed(b.offset(-1, -1, -1), b.offset(1, 1, 1))) {
                if (TreeScanner.leaves(n) && leaves.add(n.immutable()) && leaves.size() >= 6) {
                    return true;
                }
            }
        }
        return false;
    }
}
