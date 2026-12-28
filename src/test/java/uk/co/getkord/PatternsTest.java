package uk.co.getkord;

import static org.junit.jupiter.api.Assertions.*;
import java.util.UUID;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

class PatternsTest {
    private final Patterns pattern = new Patterns();
    @Test void steadyVanillaActivityFitsBudgets() {
        for (int i = 0; i < 1200; i++) {
            assertTrue(pattern.move(i, false));
            assertTrue(pattern.use(i));
            if (i % 4 == 0) assertTrue(pattern.shot(i));
            if (i % 2 == 0) {
                assertTrue(pattern.transfer(i));
                assertTrue(pattern.handSwap(i));
                assertTrue(pattern.thrown(i));
            }
        }
    }
    @Test void onlyBurstsExhaustIndependentBudgets() {
        for (int i = 0; i < 24; i++) pattern.shot(0);
        assertFalse(pattern.shot(0));
        assertTrue(pattern.thrown(0));
        for (int i = 0; i < 32; i++) {
            pattern.move(0, false);
            pattern.transfer(0);
            pattern.handSwap(0);
            pattern.use(0);
            pattern.thrown(0);
        }
        assertFalse(pattern.move(0, false));
        assertFalse(pattern.transfer(0));
        assertFalse(pattern.handSwap(0));
        assertFalse(pattern.use(0));
        assertFalse(pattern.thrown(0));
        assertTrue(pattern.shot(20));
    }
    @Test void legitimateShortFoodsAndUnknownDurations() {
        assertFalse(Patterns.tooEarly(0, 1.6f, false));
        assertFalse(Patterns.tooEarly(5, .25f, false));
        assertFalse(Patterns.tooEarly(31, 1.6f, false));
        assertTrue(Patterns.tooEarly(4, 1.6f, true));
        assertTrue(Patterns.tooEarly(17, 1.6f, false));
        assertFalse(Patterns.tooEarly(17, 1.6f, true));
    }
    @Test void fiveIndependentFindsExcludeSameVeinAndLongMiningRuns() {
        UUID world = UUID.randomUUID();
        for (int i = 0; i < 10; i++) assertFalse(pattern.block(i, world, i % 3, -58, 0, true));
        for (int i = 0; i < 150; i++) assertFalse(pattern.block(i + 20, world, i, -58, 0, false));
        for (int i = 1; i <= 4; i++) assertFalse(pattern.block(i + 200, world, i * 20, -58, 0, true));
        assertTrue(pattern.block(210, world, 100, -58, 0, true));
    }
    @Test void buildingNeedsRepeatedUnderfootPattern() {
        for (int x = 0; x < 14; x++)
            assertEquals(Patterns.Placement.NONE, pattern.place(x * 3, x, 64, 0, true, false));
        for (int x = 14; x < 17; x++)
            assertEquals(Patterns.Placement.NONE, pattern.place(x * 3, x, 64, 0, true, true));
        assertEquals(Patterns.Placement.SCAFFOLD, pattern.place(51, 17, 64, 0, true, true));
        for (int y = 65; y <= 67; y++) pattern.place(51 + (y - 64) * 3, 17, y, 0, true, true);
        assertEquals(Patterns.Placement.TOWER, pattern.place(63, 17, 68, 0, true, true));
    }
    @Test void fishNeedsBiteOnSameHookAndRepeatedInstantReaction() {
        var hook = UUID.randomUUID();
        pattern.bite(0, hook);
        assertFalse(pattern.catchFish(0, UUID.randomUUID()));
        for (int i = 1; i <= 5; i++) {
            pattern.bite(i * 80, hook);
            assertEquals(i == 5, pattern.catchFish(i * 80 + 1, hook));
        }
    }
    @Test void totemsAndVelocityRemainAdvisoryStreaks() {
        for (int i = 1; i <= 3; i++) {
            pattern.totem(i * 100);
            assertEquals(i == 3, pattern.refill(i * 100 + 2));
            assertFalse(pattern.refill(i * 100 + 2));
            assertEquals(i == 3, pattern.ignoredImpulse(true, i * 100));
        }
        assertFalse(pattern.ignoredImpulse(false, 310));
        assertFalse(pattern.ignoredImpulse(true, 320));
        var impulse = new Movement.Impulse(0, new Location(null, 3, 3, 3), -1, 0);
        assertEquals(.5, impulse.projection(new Location(null, 2.5, 3, 3)));
    }
    @Test void sameTickAndTimeGapsDontBuildStreaks() {
        var streak = new Streak();
        for (int i = 0; i < 40; i++) assertFalse(streak.test(true, 20, 4, 3));
        assertFalse(streak.test(true, 21, 4, 3));
        assertFalse(streak.test(true, 26, 4, 3));
        assertFalse(streak.test(true, 27, 4, 3));
        assertTrue(streak.test(true, 28, 4, 3));
        assertFalse(streak.test(false, 29, 4, 3));
    }
}
