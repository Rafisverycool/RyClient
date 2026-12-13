package com.altarmacro.core;

import com.altarmacro.altar.calc.*;
import com.altarmacro.altar.macro.*;
import com.altarmacro.bazaar.craft.*;
import com.altarmacro.bazaar.data.*;
import com.altarmacro.bazaar.finder.*;
import com.altarmacro.bazaar.flipper.*;
import com.altarmacro.combat.*;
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


import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

public final class TextFilter {
    private static final String ID = "(?:m|mini|mega|M)\\d+[A-Za-z]{0,3}\\b";
    private static final Pattern DATE_ID = Pattern.compile("(\\d{1,2}/\\d{1,2}/\\d{2,4})\\s+(?:m|mini|mega|M)\\d+[A-Za-z]{0,3}\\b");
    private static final Pattern LABEL_ID = Pattern.compile("((?:Server|server):?\\s+)(?:m|mini|mega|M)\\d+[A-Za-z]{0,3}\\b");

    private TextFilter() {
    }

    private static MacroConfig.MiscCfg cfg() {
        MacroConfig var0 = AltarMacroClient.config();
        return var0 != null && var0.misc != null && var0.moduleOn("MISC") ? var0.misc : null;
    }

    private static String realName() {
        return Minecraft.getInstance().getUser().getName();
    }

    private static boolean nameOn(MacroConfig.MiscCfg var0) {
        return var0.nameOn && var0.fakeName != null && !var0.fakeName.isBlank();
    }

    public static String apply(String var0) {
        MacroConfig.MiscCfg var1 = cfg();
        if (var1 != null && var0 != null && !var0.isEmpty()) {
            if (nameOn(var1)) {
                String var2 = realName();
                if (!var2.isEmpty() && var0.contains(var2) && !var0.contains(var1.fakeName)) {
                    var0 = var0.replace(var2, var1.fakeName);
                }
            }

            if (var1.hideServerId && mightHaveId(var0) && (DATE_ID.matcher(var0).find() || LABEL_ID.matcher(var0).find())) {
                var0 = DATE_ID.matcher(var0).replaceAll("$1");
                var0 = LABEL_ID.matcher(var0).replaceAll("$1hidden");
            }

            return var0;
        } else {
            return var0;
        }
    }

    private static boolean mightHaveId(String var0) {
        return var0.indexOf(47) >= 0 || var0.contains("erver");
    }

    public static FormattedCharSequence apply(FormattedCharSequence var0) {
        MacroConfig.MiscCfg var1 = cfg();
        if (var1 != null && var0 != null) {
            boolean var2 = nameOn(var1);
            boolean var3 = var1.hideServerId;
            if (!var2 && !var3) {
                return var0;
            } else {
                StringBuilder var4 = new StringBuilder();
                var0.accept((var1x, var2x, var3x) -> {
                    var4.appendCodePoint(var3x);
                    return true;
                });
                String var5 = var4.toString();
                String var6 = var2 ? realName() : "";
                boolean var7 = var2 && !var6.isEmpty() && var5.contains(var6) && !var5.contains(var1.fakeName);
                boolean var8 = var3 && mightHaveId(var5) && (DATE_ID.matcher(var5).find() || LABEL_ID.matcher(var5).find());
                if (!var7 && !var8) {
                    return var0;
                } else {
                    ArrayList var9 = new ArrayList(var5.length());
                    var0.accept((var1x, var2x, var3x) -> {
                        for (int var4x = Character.charCount(var3x); var4x > 0; var4x--) {
                            var9.add(var2x);
                        }

                        return true;
                    });
                    TextFilter.Styled var10 = new TextFilter.Styled(var5, var9);
                    if (var7) {
                        var10 = var10.replace(Pattern.compile(Pattern.quote(var6)), var1xx -> var1.fakeName);
                    }

                    if (var8) {
                        var10 = var10.replace(DATE_ID, var0x -> var0x.group(1));
                        var10 = var10.replace(LABEL_ID, var0x -> var0x.group(1) + "hidden");
                    }

                    if (var10.text.equals(var5)) {
                        return var0;
                    } else {
                        String var11 = var10.text;
                        List var12 = var10.styles;
                        return var2x -> {
                            int var3x = 0;
                            int var4x = 0;

                            while (var3x < var11.length()) {
                                int var5x = var11.codePointAt(var3x);
                                if (!var2x.accept(var4x++, (Style)var12.get(var3x), var5x)) {
                                    return false;
                                }

                                var3x += Character.charCount(var5x);
                            }

                            return true;
                        };
                    }
                }
            }
        } else {
            return var0;
        }
    }

    private record Styled(String text, List<Style> styles) {
        TextFilter.Styled replace(Pattern var1, Function<Matcher, String> var2) {
            Matcher var3 = var1.matcher(this.text);
            StringBuilder var4 = new StringBuilder();
            ArrayList var5 = new ArrayList();
            int var6 = 0;

            boolean var7;
            for (var7 = false; var3.find(); var6 = var3.end()) {
                var7 = true;
                var4.append(this.text, var6, var3.start());
                var5.addAll(this.styles.subList(var6, var3.start()));
                String var8 = var2.apply(var3);
                int var9 = var3.groupCount() >= 1 && var3.group(1) != null && var8.startsWith(var3.group(1)) ? var3.group(1).length() : 0;
                var4.append(var8);
                var5.addAll(this.styles.subList(var3.start(), var3.start() + var9));
                Style var10 = this.styles.get(Math.min(this.styles.size() - 1, var3.start() + var9));

                for (int var11 = var9; var11 < var8.length(); var11++) {
                    var5.add(var10);
                }
            }

            if (!var7) {
                return this;
            } else {
                var4.append(this.text, var6, this.text.length());
                var5.addAll(this.styles.subList(var6, this.text.length()));
                return new TextFilter.Styled(var4.toString(), var5);
            }
        }
    }
}
