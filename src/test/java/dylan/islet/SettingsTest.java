package dylan.islet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonParser;
import dylan.islet.hud.SlotSettings;
import org.junit.jupiter.api.Test;

class SettingsTest {
    @Test
    void damagedFieldsLeaveOtherPreferencesIntact() throws IllegalAccessException {
        var saved = JsonParser.parseString("""
            {"rarityStyle":"OLD_OPTION", "rarityStrength":999, "cornerText":false}
            """).getAsJsonObject();
        var settings = Settings.section(saved, new SlotSettings());
        assertEquals(SlotSettings.Style.SQUARE, settings.rarityStyle);
        assertEquals(100, settings.rarityStrength);
        assertFalse(settings.cornerText);
    }
}
