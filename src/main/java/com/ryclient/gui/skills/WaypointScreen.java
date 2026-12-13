package com.ryclient.gui.skills;

import com.ryclient.gui.Theme;
import com.ryclient.fish.config.ModConfig;
import com.ryclient.gui.FlatButton;
import com.ryclient.gui.GuiUtil;
import com.ryclient.pathfinding.RouteCommands;
import com.ryclient.pathfinding.Routes;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class WaypointScreen extends Screen {
    private static final int W = 236;
    private static final int H = 82;
    private final Routes.Book book;
    private final ModConfig.RouteStep step;
    private int x;
    private int y;

    public WaypointScreen(Routes.Book var1, ModConfig.RouteStep var2) {
        super(Component.literal("Waypoint"));
        this.book = var1;
        this.step = var2;
    }

    public static ModConfig.RouteStep open() {
        return Minecraft.getInstance().gui.screen() instanceof WaypointScreen var0 ? var0.step : null;
    }

    private List<ModConfig.RouteStep> steps() {
        ModConfig.Route var1 = this.book.current();
        return var1 == null ? List.of() : var1.steps;
    }

    private int index() {
        List var1 = this.steps();

        for (int var2 = 0; var2 < var1.size(); var2++) {
            if (var1.get(var2) == this.step) {
                return var2;
            }
        }

        return -1;
    }

    static <T> void move(List<T> var0, int var1, int var2) {
        var2 = Math.clamp((long)var2, 0, var0.size() - 1);
        if (var1 >= 0 && var1 != var2) {
            var0.add(var2, var0.remove(var1));
        }
    }

    private void moveTo(int var1) {
        move(this.steps(), this.index(), var1);
        ModConfig.get().save();
    }

    @Override
    protected void init() {
        this.x = (this.width - 236) / 2;
        this.y = this.height - 82 - 50;
        this.button("First", 12, 32, 50, () -> this.moveTo(0));
        this.button("Earlier", 66, 32, 50, () -> this.moveTo(this.index() - 1));
        this.button("Later", 120, 32, 50, () -> this.moveTo(this.index() + 1));
        this.button("Last", 174, 32, 50, () -> this.moveTo(this.steps().size() - 1));
        this.button("Delete", 12, 56, 50, () -> {
            int var1 = this.index();
            if (var1 >= 0) {
                this.steps().remove(var1);
            }

            ModConfig.get().save();
            this.onClose();
        });
        this.addRenderableWidget(
            FlatButton.builder(Component.literal("Done"), var1 -> this.onClose()).bounds(this.x + 174, this.y + 56, 50, 18).primary().build()
        );
    }

    private void button(String var1, int var2, int var3, int var4, Runnable var5) {
        this.addRenderableWidget(FlatButton.builder(Component.literal(var1), var1x -> var5.run()).bounds(this.x + var2, this.y + var3, var4, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        GuiUtil.roundedPanel(var1, this.x, this.y, 236, 82, 10, Theme.panel() | -268435456, Theme.edge());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor var1, int var2, int var3, float var4) {
        super.extractRenderState(var1, var2, var3, var4);
        var1.text(
            this.font,
            RouteCommands.typeName(this.step.type) + " waypoint: " + (this.index() + 1) + " of " + this.steps().size(),
            this.x + 14,
            this.y + 13,
            -724230,
            false
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
