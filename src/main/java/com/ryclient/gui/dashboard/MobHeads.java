package com.ryclient.gui.dashboard;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Mob face icons, cut straight out of each mob's own entity texture (so they always match the game and its resource
 * pack). Mobs without a face recipe here fall back to their spawn egg.
 */
public final class MobHeads {
    /** One textured piece of a face: a region of a texture drawn at (dx, dy) on a cw x ch grid of texture pixels. */
    private record Layer(Identifier tex, int texW, int texH, int u, int v, int w, int h, int dx, int dy) {
    }

    private record Face(int cw, int ch, Layer... layers) {
    }

    private static final Map<String, Face> FACES = new HashMap<>();

    private static Layer l(String path, int texW, int texH, int u, int v, int w, int h, int dx, int dy) {
        return new Layer(Identifier.withDefaultNamespace("textures/entity/" + path), texW, texH, u, v, w, h, dx, dy);
    }

    private static void add(String id, int cw, int ch, Layer... layers) {
        FACES.put("minecraft:" + id, new Face(cw, ch, layers));
    }

    static {
        add("zombie", 8, 8, l("zombie/zombie.png", 64, 64, 8, 8, 8, 8, 0, 0), l("zombie/zombie.png", 64, 64, 40, 8, 8, 8, 0, 0));
        add("skeleton", 8, 8, l("skeleton/skeleton.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("wither_skeleton", 8, 8, l("skeleton/wither_skeleton.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("creeper", 8, 8, l("creeper/creeper.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("enderman", 8, 8, l("enderman/enderman.png", 64, 32, 8, 8, 8, 8, 0, 0), l("enderman/enderman_eyes.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("blaze", 8, 8, l("blaze/blaze.png", 64, 32, 8, 8, 8, 8, 0, 0));
        add("player", 8, 8, l("player/wide/steve.png", 64, 64, 8, 8, 8, 8, 0, 0), l("player/wide/steve.png", 64, 64, 40, 8, 8, 8, 0, 0));
        add("spider", 8, 8, l("spider/spider.png", 64, 32, 40, 12, 8, 8, 0, 0), l("spider/spider_eyes.png", 64, 32, 40, 12, 8, 8, 0, 0));
        add("cave_spider", 8, 8, l("spider/cave_spider.png", 64, 32, 40, 12, 8, 8, 0, 0), l("spider/spider_eyes.png", 64, 32, 40, 12, 8, 8, 0, 0));
        add("slime", 8, 8,
            l("slime/slime.png", 64, 32, 8, 8, 8, 8, 0, 0), l("slime/slime.png", 64, 32, 6, 22, 6, 6, 1, 1),
            l("slime/slime.png", 64, 32, 34, 2, 2, 2, 1, 2), l("slime/slime.png", 64, 32, 34, 6, 2, 2, 5, 2),
            l("slime/slime.png", 64, 32, 33, 9, 1, 1, 4, 5));
        Layer[] magma = new Layer[8];
        for (int r = 0; r < 8; r++) {
            magma[r] = l("slime/magmacube.png", 64, 64, 8 + (r >= 4 ? 32 : 0), (r % 4) * 9 + 8, 8, 1, 0, r);
        }
        add("magma_cube", 8, 8, magma);
        add("ghast", 32, 32, l("ghast/ghast.png", 128, 64, 32, 32, 32, 32, 0, 0));
        add("iron_golem", 8, 10, l("iron_golem/iron_golem.png", 128, 128, 8, 8, 8, 10, 0, 0), l("iron_golem/iron_golem.png", 128, 128, 26, 2, 2, 4, 3, 6));
        add("witch", 8, 10, l("witch/witch.png", 64, 128, 8, 8, 8, 10, 0, 0), l("witch/witch.png", 64, 128, 26, 2, 2, 4, 3, 6));
        add("pig", 8, 8, l("pig/pig_temperate.png", 64, 64, 8, 8, 8, 8, 0, 0), l("pig/pig_temperate.png", 64, 64, 17, 17, 4, 3, 2, 4));
        add("cow", 8, 8, l("cow/cow_temperate.png", 64, 64, 6, 6, 8, 8, 0, 0));
        add("sheep", 6, 6, l("sheep/sheep.png", 64, 32, 8, 8, 6, 6, 0, 0));
        add("wolf", 6, 6, l("wolf/wolf.png", 64, 32, 4, 4, 6, 6, 0, 0));
    }

    private MobHeads() {
    }

    public static boolean hasFace(EntityType<?> type) {
        return FACES.containsKey(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
    }

    /** Draws the mob's face in a size x size box (its spawn egg). */
    public static void draw(GuiGraphicsExtractor g, EntityType<?> type, int x, int y, int size) {
        // every mob shows its spawn egg, so the list looks the same for all of them
        Face face = null;
        if (face == null) {
            ItemStack egg = egg(type);
            g.item(egg, x + (size - 16) / 2, y + (size - 16) / 2);
            return;
        }
        int px = Math.max(1, size / Math.max(face.cw(), face.ch()));
        int ox = x + (size - face.cw() * px) / 2;
        int oy = y + (size - face.ch() * px) / 2;
        for (Layer l : face.layers()) {
            g.blit(RenderPipelines.GUI_TEXTURED, l.tex(), ox + l.dx() * px, oy + l.dy() * px, (float) l.u(), (float) l.v(),
                l.w() * px, l.h() * px, l.w(), l.h(), l.texW(), l.texH());
        }
    }

    private static ItemStack egg(EntityType<?> type) {
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        Item item = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(id.getNamespace(), id.getPath() + "_spawn_egg")).orElse(Items.EGG);
        return new ItemStack(item);
    }
}
