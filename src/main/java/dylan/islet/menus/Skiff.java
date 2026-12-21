package dylan.islet.menus;

import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;

//Seven lanes. Every third wave rains fire on alternating lanes, including the last star's lane.
final class Skiff {
    static final int FALL = 36;

    record Wave(int lane, int start, boolean fire) {
        boolean in(int column) {
            return fire ? lane % 2 == column % 2 : lane == column;
        }
    }

    final ArrayDeque<Wave> waves = new ArrayDeque<>();
    int lives = 3, score, streak, ticks;
    int target = 3, x = 140, previousX = x;
    private int next, count, lane = 3;

    int multiplier() {
        return Math.min(4, 1 + streak / 5);
    }

    void tick() {
        if (lives == 0) return;
        previousX = x;
        x += Math.clamp(20 + target * 40 - x, -12, 12);
        if (ticks == next) {
            boolean fire = count % 3 == 2;
            if (!fire && count > 0) {
                //Even at top speed there's time to cross three lanes before the next catch.
                int low = Math.max(0, lane - 3), high = Math.min(6, lane + 3);
                int pick = ThreadLocalRandom.current().nextInt(low, high);
                lane = pick >= lane ? pick + 1 : pick;
            }
            waves.add(new Wave(lane, ticks, fire));
            next += Math.max(12, 24 - count++ / 3);
        }
        ticks++;
        Wave wave = waves.peek();
        if (wave == null || ticks - wave.start < FALL) return;
        waves.remove();
        if (wave.in(x / 40) == wave.fire) {
            lives--;
            streak = 0;
        } else if (!wave.fire) {
            score += multiplier();
            streak++;
        }
    }
}
