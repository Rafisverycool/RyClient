package com.ryclient.pathfinding.aotv;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * After a right-click: waits for the server to actually move you, and counts teleports that never happen. A teleport
 * is a one-tick jump your speed can't explain, so falling between air hops never counts as one.
 */
public final class TeleportWatch {
    public enum Result { WAITING, DONE, MISSED }

    private Vec3 prev;
    private Vec3 prevVel;
    private int waited;
    public int misses;

    public boolean waiting() {
        return this.prev != null;
    }

    public void begin(LocalPlayer p) {
        this.prev = p.position();
        this.prevVel = p.getDeltaMovement();
        this.waited = 0;
    }

    public void reset() {
        this.prev = null;
        this.misses = 0;
    }

    /** DONE on the jump, MISSED after ~0.6 s of nothing. */
    public Result tick(LocalPlayer p) {
        if (this.prev == null) {
            return Result.DONE;
        }
        Vec3 now = p.position();
        boolean jumped = now.subtract(this.prev).subtract(this.prevVel).length() > 2.5;
        this.prev = now;
        this.prevVel = p.getDeltaMovement();
        if (jumped) {
            this.prev = null;
            this.misses = 0;
            return Result.DONE;
        }
        if (++this.waited > 12) {
            this.prev = null;
            this.misses++;
            return Result.MISSED;
        }
        return Result.WAITING;
    }
}
