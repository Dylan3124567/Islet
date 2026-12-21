package dylan.islet.popups;

import dylan.islet.Skyblock;
import dylan.islet.words.Words;
import java.util.Locale;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

//The title and chat banner can arrive in either order. Match the server's original text before translation.
final class Discovery {
    private static String title = "", subtitle = "", area = "";
    private static int titleAge, subtitleAge, bannerAge;
    private static Component held, heldSubtitle;

    static void setup() {
        ClientReceiveMessageEvents.ALLOW_TITLE.register(text -> {
            held = heldSubtitle = null;
            title = clean(Skyblock.plain(text));
            titleAge = 30;
            if (duplicate(title)) return false;
            //Only defer the exact discovery heading while waiting for its chat block to finish.
            var settings = Popups.settings;
            if (Skyblock.on() && settings.enabled && !Minecraft.getInstance().gui.hud.isHidden()
                    && (settings.progress == PopupSettings.Show.POPUP || settings.progress == PopupSettings.Show.BOTH)
                    && title.equals("new area discovered")) held = text;
            return held == null;
        });
        ClientReceiveMessageEvents.ALLOW_SUBTITLE.register(text -> {
            subtitle = clean(Skyblock.plain(text));
            subtitleAge = 30;
            if (held != null) {
                heldSubtitle = text;
                return false;
            }
            return !duplicate(subtitle);
        });
        ClientReceiveMessageEvents.CLEAR_TITLES.register(reset -> {
            titleAge = subtitleAge = 0;
            held = heldSubtitle = null;
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (titleAge > 0) titleAge--;
            if (held != null && titleAge <= 15) {
                if (heldSubtitle != null) mc.gui.hud.setSubtitle(Words.line(heldSubtitle));
                mc.gui.hud.setTitle(Words.line(held));
                held = heldSubtitle = null;
            }
            if (subtitleAge > 0) subtitleAge--;
            if (bannerAge > 0) bannerAge--;
        });
        Skyblock.onChange(on -> {
            titleAge = subtitleAge = bannerAge = 0;
            held = heldSubtitle = null;
        });
    }

    static void shown(Popup popup) {
        area = popup.lines().isEmpty() ? "" : clean(Skyblock.plain(popup.lines().getFirst()));
        bannerAge = 30;
        if (held != null) {
            held = heldSubtitle = null;
            return;
        }
        if (titleAge > 0 && duplicate(title) || subtitleAge > 0 && duplicate(subtitle) && (titleAge == 0 || title.isEmpty()))
            Minecraft.getInstance().gui.hud.clearTitles();
    }

    private static boolean duplicate(String text) {
        return bannerAge > 0 && !text.isEmpty() && (text.equals("new area discovered") || text.equals(area));
    }

    private static String clean(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("^[^\\p{L}\\d]+|[^\\p{L}\\d]+$", "");
    }
}
