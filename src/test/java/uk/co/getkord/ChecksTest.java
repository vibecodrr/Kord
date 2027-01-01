package uk.co.getkord;

import static org.junit.jupiter.api.Assertions.*;
import static uk.co.getkord.Motion.Fault.*;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

class ChecksTest {
    @Test void visibleFaceAndDelayedSteps() {
        assertTrue(Geometry.anyVisible(new BoundingBox(0,0,0,1,1,1),
                p -> p.getY()==.5 && p.getX()==1 && p.getZ()==.5));
        var motion = new Motion();
        for(int i=0;i<14;i++) assertTrue(motion.horizontal(0,.32,.405,false));
        assertFalse(motion.horizontal(0,.62,.405,false));
    }
    @Test void standardAndBoostedJumpTracesAreLegal() {
        for (double impulse : new double[] {.42, .52, .62, .82, 1.22}) {
            Motion motion = new Motion();
            double limit = Motion.riseLimit(impulse, .08);
            double y = 0, dy = impulse;
            motion.observe(0, true, false, limit, 14);
            for (int tick = 0; tick < 60; tick++) {
                y += dy;
                dy = (dy - .08) * .98;
                assertEquals(NONE, motion.observe(Math.max(0, y), y <= 0, false, limit, 14));
                if (y <= 0) break;
            }
        }
    }

    @Test void fallingAndWalkingDownSlabsAreLegal() {
        Motion motion = new Motion();
        for (int i = 0; i < 30; i++)
            assertEquals(NONE, motion.observe(100 - .5 * i, true, false, 2, 14));
        for (int i = 0; i < 30; i++)
            assertEquals(NONE, motion.observe(85 - i * 2, false, false, 2, 14));
        assertTrue(motion.descent() > 50);
        assertEquals(NONE, motion.observe(0, true, false, 2, 14));
        assertEquals(0, motion.descent());
    }

    @Test void verticalFlightAndSecondJump() {
        Motion motion = new Motion();
        motion.observe(60, true, false, 2, 14);
        assertEquals(ASCENT, motion.observe(63, false, false, 2, 14));
        motion.observe(62, true, false, 2, 14);
        for (double y : new double[]{62.4, 63, 63.2, 63, 62.4, 62})
            assertEquals(NONE, motion.observe(y, false, false, 2, 14));
        assertEquals(AIR_JUMP, motion.observe(62.8, false, false, 2, 14));
    }

    @Test void stationaryFlightAndWaterWalking() {
        for (boolean water : new boolean[]{false, true}) {
            Motion motion = new Motion();
            motion.observe(64, true, false, 2, 14);
            Motion.Fault fault = NONE;
            for (int i = 0; i < 20 && fault == NONE; i++) fault = motion.observe(64, false, water, 2, 14);
            assertEquals(water ? WATER_WALK : HOVER, fault);
        }
    }

    @Test void sprintJumpsAndBatchedMovesFitBudget() {
        Motion motion = new Motion();
        for (int i = 0; i < 1000; i++) assertTrue(motion.horizontal(i, .36, .405, false));
        for (int i = 0; i < 8; i++) assertTrue(motion.horizontal(1005, .4, .405, false));
        assertFalse(motion.horizontal(1005, .4, .405, false));
    }

    @Test void sustainedSpeedAndLargeStepsBlocked() {
        Motion motion = new Motion();
        assertFalse(motion.horizontal(0, 1.7, .405, false));
        int blocked = 0;
        for (int i = 0; i < 100; i++) if (!motion.horizontal(i, .62, .405, false)) blocked++;
        assertTrue(blocked > 25);
    }

    @Test void recordedWalkAndSprintStepsCopeWithSlowTicksWithoutDoublingCredit() {
        for (boolean bedrock : new boolean[]{false, true}) {
            Motion motion = new Motion();
            for (int i=0; i<500; ++i) {
                long time = motion.elapsed(i / 2, i / 6 * 300L);
                assertTrue(motion.horizontal(time, bedrock ? .22 : .32, .405, bedrock));
                assertTrue(time <= i);
            }
            assertFalse(motion.horizontal(500, 2, .405, bedrock));
        }
    }

    @Test void onlyRecentlyMovingVictimsGetLimitedReachCompensation() {
        var history = new TargetHistory();
        var eye = new Vector(0,1.62,0);
        var old = new BoundingBox(-.3,0,3,.3,1.8,3.6);
        var current = old.clone().shift(0,0,.7);
        history.record(30, old);
        history.record(31, current);
        assertEquals(3.3,history.closest(eye,current,3.7,70,32),.0001);
        assertEquals(3.7,history.closest(eye,current,3.7,70,37));
        history.clear();
        assertEquals(3.7,history.closest(eye,current,3.7,70,32));
    }

    @Test void rateCannotBeRefilledByStaleTimestamps() {
        Budget b = new Budget();
        assertTrue(b.take(20, 4, 4, 1));
        assertFalse(b.take(0, 1, 4, 1));
        assertFalse(b.take(20, 1, 4, 1));
        assertTrue(b.take(21, 1, 4, 1));
    }

    @Test void rangeUsesClosestPointIncludingLargeEntities() {
        BoundingBox box = new BoundingBox(3, 10, -1, 8, 15, 1);
        assertEquals(3, Geometry.distance(new Vector(0, 11, 0), box));
        assertEquals(0, Geometry.distance(new Vector(7, 11, 0), box));
        assertEquals(5, Geometry.distance(new Vector(0, 6, 0), box));
    }

    @Test void exposedCornerIsVisible() {
        BoundingBox box = new BoundingBox(1, 1, 1, 2, 2, 2);
        assertTrue(Geometry.anyVisible(box, p -> p.getY() > 1.95 && p.getX() < 1.05));
        assertFalse(Geometry.anyVisible(box, p -> false));
    }

    @Test void backHitsUseDirectionAndSize() {
        var eye = new Location(null, 0, 0, 0);
        assertTrue(Geometry.behind(eye, new BoundingBox(-.3, -1, -3, .3, .8, -2.4)));
        assertFalse(Geometry.behind(eye, new BoundingBox(-.3, -1, 2.4, .3, .8, 3)));
        assertFalse(Geometry.behind(eye, new BoundingBox(-2, -2, -2, 2, 2, 1)));
    }

    @Test void targetsResetPerTick() {
        Session s = new Session();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        assertFalse(s.tooManyTargets(a, 10));
        assertFalse(s.tooManyTargets(b, 10));
        assertFalse(s.tooManyTargets(a, 10));
        assertTrue(s.tooManyTargets(c, 10));
        assertFalse(s.tooManyTargets(c, 11));
    }

    @Test void suspiciousClickCadenceIsAdvisory() {
        var regular = new Session.Rhythm();
        var irregular = new Session.Rhythm();
        boolean alert = false;
        for (int i = 0; i < 35; i++) {
            alert |= regular.sample(1000 + i * 60);
            assertFalse(irregular.sample(1000 + i * 60 + (i % 2) * 15));
        }
        assertTrue(alert);
    }

    @Test void miningHandlesInstantBreaksAndFasterTools() {
        var mine = new Session.Mine(UUID.randomUUID(), 0, 1, 2, null, 10, .02f);
        assertTrue(mine.premature(11, .02f));
        assertFalse(mine.premature(11, 1f));
        assertFalse(mine.premature(16, .1f));
        assertFalse(mine.premature(58, .02f));
    }

    @Test void evidenceIsBoundedAndNotificationsAreDebounced() {
        Session s = new Session();
        assertTrue(s.record(0, "Speed", "first", 60));
        assertFalse(s.record(1, "Speed", "second", 60));
        for (int i = 2; i < 100; i++) s.record(i, "Speed", "move", 60);
        assertEquals(100, s.flags);
        assertEquals(12, s.notes().spliterator().getExactSizeIfKnown());
        assertTrue(s.record(121, "Speed", "later", 60));
    }
}
