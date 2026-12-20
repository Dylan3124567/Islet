package dylan.islet.hud;

import dylan.islet.Range;

public class SlotSettings {
    public enum Style { SQUARE, CIRCLE }

    public boolean rarityBackground = true;
    public Style rarityStyle = Style.SQUARE;
    @Range(min = 5, max = 100)
    public int rarityStrength = 45;
    public boolean cornerText = true;
    public boolean sellValue = true;
}
