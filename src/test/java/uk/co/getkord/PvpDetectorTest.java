package uk.co.getkord;

import static org.junit.jupiter.api.Assertions.*;
import static uk.co.getkord.PvpDetector.Verdict.*;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.util.BoundingBox;
import org.junit.jupiter.api.Test;

class PvpDetectorTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID();
    private final PvpDetector detector = new PvpDetector();
    private long tick;
    @Test void fastLargeAlternatingLocksDoNotNeedTwentyFourHits() {
        for (int i=0; i<6; i++) {
            var hit = new PvpDetector.Strike(2*i,100*i,i%2==0?a:b,i%2==0?70:-70,.2,.4,2,40);
            assertEquals(i==5?HOLD:NONE,detector.strike(hit,false,30));
        }
    }
    private PvpDetector.Verdict window(boolean bedrock, int hold, boolean fixed, boolean swaps,
                                       boolean precise, boolean moving) {
        PvpDetector.Verdict last = NONE;
        for (int i = 0; i < 12; ++i) {
            tick += fixed ? 3 : (i % 4) + 2;
            boolean even = i % 2 == 0;
            var hit = new PvpDetector.Strike(tick, tick * 50, swaps && even ? b : a,
                    swaps ? (even ? 40 : -40) : moving ? 6 * i : 0,
                    precise ? .08 : 2, .5, 2.1, 45);
            last = detector.strike(hit, bedrock, hold);
        }
        return last;
    }
    private PvpDetector.Verdict precise(boolean bedrock) {
        return window(bedrock, 30, true, false, true, true);
    }

    @Test void trackingAndTimingRequireTwoIndependentWindowsThenExpire() {
        assertEquals(BOT_REVIEW, precise(false));
        assertEquals(0, detector.remaining(tick));
        assertEquals(HOLD, precise(false));
        assertEquals(2, detector.evidence().streak());
        assertEquals(30, detector.remaining(tick));
        assertEquals(HELD, detector.strike(new PvpDetector.Strike(tick + 1, 0, b, 0, 0, 0, 2, 300), false, 30));
        assertEquals(0, detector.remaining(tick + 30));
        tick += 30;
        assertEquals(BOT_REVIEW, precise(false));
    }

    @Test void bedrockNeedsThreeWindows() {
        assertEquals(BOT_REVIEW, precise(true));
        assertEquals(BOT_REVIEW, precise(true));
        assertEquals(HOLD, precise(true));
    }

    @Test void jitterAndSmallAimErrorDoNotHideRepeatedTracking() {
        for (int round=0; round<2; round++) for (int i=0; i<12; i++) {
            tick += i % 4 == 0 ? 4 : 3;
            var hit = new PvpDetector.Strike(tick, tick*50, a, i*5, .9, 2.5, 2, 50);
            assertEquals(i != 11 ? NONE : round == 0 ? BOT_REVIEW : HOLD, detector.strike(hit,false,30));
        }
    }

    @Test void impossibleEvidenceNeedsSeparateTicksAndExpires() {
        for(int i=0;i<20;i++) assertEquals(NONE,detector.impossible(1,30,false));
        for(int i=0;i<5;i++) assertEquals(NONE,detector.impossible(50+i,30,false));
        assertEquals(BOT_REVIEW,detector.impossible(56,0,false));
        assertEquals(0,detector.remaining(56));
        for(int i=0;i<7;i++) assertEquals(NONE,detector.impossible(80+i,30,true));
        assertEquals(HOLD,detector.impossible(87,30,true));
    }

    @Test void stationaryDuelAndTimingAloneAreNotBots() {
        for (int i = 0; i < 20; ++i) {
            assertEquals(NONE, window(false, 30, true, false, true, false));
            assertEquals(NONE, window(false, 30, true, false, false, true));
        }
    }

    @Test void mixedResultsClearTheStreak() {
        assertEquals(BOT_REVIEW, precise(false));
        assertEquals(AIM_REVIEW, window(false, 30, false, false, true, true));
        assertEquals(BOT_REVIEW, precise(false));
    }

    @Test void rapidAccurateRetargetsCanCorroborateEvenWithTimingVariation() {
        assertEquals(BOT_REVIEW, window(false, 30, false, true, true, true));
        assertEquals(HOLD, window(false, 30, false, true, true, true));
        assertEquals(11, detector.evidence().switches());
        assertTrue(detector.evidence().regular() < 10);
    }

    @Test void monitorCannotStartAHold() {
        for (int i = 0; i < 10; ++i) assertEquals(BOT_REVIEW, window(false, 0, true, false, true, true));
        assertEquals(0, detector.remaining(tick));
    }

    @Test void staleHighPingBatchedAndCloseSamplesNeverAccumulate() {
        for (int i = 0; i < 60; ++i) {
            tick += 2;
            assertEquals(NONE, detector.strike(new PvpDetector.Strike(tick, tick * 50, a, i * 4, 0, 0, 2, 220), false, 30));
            assertEquals(NONE, detector.strike(new PvpDetector.Strike(tick, tick * 50, a, i * 4, 0, 0, .4, 50), false, 30));
        }
        assertEquals(BOT_REVIEW, precise(false));
        tick += 60;
        assertEquals(BOT_REVIEW, precise(false));
        for (int i = 0; i < 40; i++)
            assertEquals(NONE, detector.strike(new PvpDetector.Strike(tick, tick * 50, a, i * 6, 0, 0, 2, 40), false, 30));
        assertEquals(0, detector.progress());
    }

    @Test void stalledServerResetsPriorEvidence() {
        assertEquals(BOT_REVIEW, precise(false));
        detector.strike(new PvpDetector.Strike(tick + 1, tick * 50 + 900, a, 0, 0, 0, 2, 40), false, 30);
        assertNull(detector.evidence());
        detector.clear();
        assertEquals(0, detector.progress());
    }

    @Test void aimSampleAccountsForYawWrapAndHeadHeight() {
        var eye = new Location(null, 0, 1.62, 0, -180, 0);
        var box = new BoundingBox(-.3, 0, -3, .3, 1.8, -2.4);
        var hit = Combat.sample(eye, a, box, 1.62, 3, 150, 50);
        assertEquals(0, hit.yawError(), .0001);
        assertEquals(0, hit.pitchError(), .0001);
        assertEquals(2.4, hit.distance(), .001);
        assertEquals(2, PvpDetector.angle(179, -179));
    }
}
