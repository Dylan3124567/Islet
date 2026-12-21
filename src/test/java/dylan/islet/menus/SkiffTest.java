package dylan.islet.menus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkiffTest {
    @Test
    void starsStayReachableAtFullSpeed() {
        Skiff game = new Skiff();
        for (int i = 0; i < 2000; i++) {
            var wave = game.waves.peek();
            if (wave != null) game.target = wave.fire() ? Math.abs(wave.lane() - 1) : wave.lane();
            game.tick();
        }
        assertEquals(3, game.lives);
        assertEquals(4, game.multiplier());
        assertTrue(game.score > 200);
    }

    @Test
    void aMissOrMeteorCostsOneHeartAndEndsTheStreak() {
        Skiff game = new Skiff();
        for (int i = 0; i < Skiff.FALL; i++) game.tick();
        assertEquals(1, game.score);
        assertEquals(1, game.streak);
        for (int i = 0; i < 3; i++) {
            var wave = game.waves.getFirst();
            assertEquals(i == 1, wave.fire());
            game.target = wave.fire() ? wave.lane() : (wave.lane() + 1) % 7;
            for (int t = 0; t < 24; t++) game.tick();
            assertEquals(2 - i, game.lives);
            assertEquals(0, game.streak);
        }
        int ticks = game.ticks;
        game.tick();
        assertEquals(ticks, game.ticks);
        assertEquals(1, game.score);
    }
}
