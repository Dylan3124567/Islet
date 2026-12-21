package dylan.islet.coop;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

//Only the co-op uses this font. The relay, history and clipboard get normal Unicode.
enum Emoji {
    SMILE("😀"), GRIN("😁"), JOY("😂"), WINK("😉"), COOL("😎"), HEART_EYES("😍"),
    CRY("😭"), ANGRY("😡"), WOW("😮"), THINK("🤔"), SLEEP("😴"), SKULL("💀"),
    HEART("❤"), BROKEN_HEART("💔"), THUMBSUP("👍"), THUMBSDOWN("👎"), WAVE("👋"), FIRE("🔥"),
    PARTY("🎉"), STAR("⭐"), GEM("💎"), PICKAXE("⛏"), CHECK("✅"), X("❌");

    static final List<Emoji> ALL = List.of(values());
    private static final FontDescription FONT = new FontDescription.Resource(Identifier.fromNamespaceAndPath("islet", "coop_emoji"));
    private static final Map<String, String> SHORTCUTS = new HashMap<>();
    private static final Pattern SHORTCUT;
    static {
        for (Emoji emoji : ALL) SHORTCUTS.put(emoji.alias, emoji.symbol);
        SHORTCUTS.putAll(Map.of("+1", "👍", "-1", "👎", "laugh", "😂", "sob", "😭", "diamond", "💎", "thinking", "🤔"));
        SHORTCUT = Pattern.compile("(?i)https?://\\S+|:(" + String.join("|", SHORTCUTS.keySet()).replace("+", "\\+") + "):");
    }

    final String alias = name().toLowerCase(Locale.ROOT);
    final String symbol;

    Emoji(String symbol) {
        this.symbol = symbol;
    }

    Component label() {
        return Component.translatable("islet.coop.emoji." + alias).append("  :" + alias + ":");
    }

    static String expand(String input) {
        return SHORTCUT.matcher(input).replaceAll(m -> m.group(1) == null ? Matcher.quoteReplacement(m.group()) : SHORTCUTS.get(m.group(1).toLowerCase(Locale.ROOT)));
    }

    static Component text(String value) {
        return Component.literal(value).withStyle(style -> style.withFont(FONT));
    }

    //EditBox measures clicks and scrolls in plain text, before any text formatter runs.
    static Font input(Font font) {
        return new Font(new Font.Provider() {
            public GlyphSource glyphs(FontDescription description) {
                return font.provider.glyphs(description.equals(FontDescription.DEFAULT) ? FONT : description);
            }

            public EffectGlyph effect() {
                return font.provider.effect();
            }
        });
    }
}
