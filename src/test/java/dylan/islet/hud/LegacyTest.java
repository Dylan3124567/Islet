package dylan.islet.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

public class LegacyTest {
    @Test
    void codesComeBackAsStyles() {
        Component text = Legacy.parse("§cRed §a§lGreen bold§r plain");
        assertEquals("Red Green bold plain", text.getString());
        assertEquals("§r§cRed §r§a§lGreen bold§r plain", Legacy.code(text).replace("§r§r", "§r"));
    }
}
