package com.altarmacro.fish.core;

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


public enum AutomationState {
    IDLE("Idle"),
    CASTING("Casting"),
    WAITING_FOR_BITE("Waiting for a bite"),
    REELING("Reeling in"),
    COMBAT_SWEEP("Clearing mobs"),
    RETURNING("Walking back to your spot"),
    PAUSED("Paused");

    private final String label;

    private AutomationState(String nullxx) {
        this.label = nullxx;
    }

    public String label() {
        return this.label;
    }

    private static AutomationState[] $values() {
        return new AutomationState[]{IDLE, CASTING, WAITING_FOR_BITE, REELING, COMBAT_SWEEP, PAUSED};
    }
}
