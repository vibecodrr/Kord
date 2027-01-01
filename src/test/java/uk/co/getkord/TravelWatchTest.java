package uk.co.getkord;

import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static uk.co.getkord.TravelWatch.Mode.*;

class TravelWatchTest {
    private final TravelWatch watch = new TravelWatch();
    @Test void airborneBoatCorrectionsContinueUntilDescentAndResetAfterGap() {
        UUID id = UUID.randomUUID();
        for(int i=0;i<9;i++) assertEquals(i>=6,watch.sample(BOAT,id,i*5,0,90,0,false));
        assertFalse(watch.sample(BOAT,id,45,0,89,0,false));
        assertFalse(watch.sample(BOAT,id,65,0,89,0,false));
    }

    @Test void glidingNeedsFourConsecutiveExcessiveSamples() {
        for (int i = 0; i < 6; i++)
            assertFalse(watch.sample(GLIDE, null, i * 5, i * 15, 120 - i, 0, false));
        for (int i = 1; i <= 4; i++)
            assertEquals(i == 4, watch.sample(GLIDE, null, 25 + i * 5, 75 + 25 * i, 114, 0, false));
    }

    @Test void swimmingAllowsShortBoostsAndTranslationMargin() {
        var translated = new TravelWatch();
        for (int i = 0; i <= 4; i++) {
            assertFalse(translated.sample(SWIM, null, i * 5, 0, 67, i * 6, true));
            assertEquals(i == 4, watch.sample(SWIM, null, i * 5, 0, 67, i * 6, false));
        }
    }

    @Test void glideSwimAndBoatWindowsCannotCombineAfterABoostOrGap() {
        for (int i = 0; i < 4; i++) assertFalse(watch.sample(GLIDE,null,5*i,i*35,70,0,false));
        for (int i = 4; i < 8; i++) assertFalse(watch.sample(SWIM,null,5*i,i*35,70,0,false));
        watch.pause(55);
        for (int i = 8; i < 15; i++) assertFalse(watch.sample(SWIM,null,5*i,i*35,70,0,false));
        for (int i = 16; i < 20; i++) assertFalse(watch.sample(SWIM,null,5*i,i*35,70,0,false));
    }

    @Test void fallingBoatsAndChangingDriversNeverBuildSharedEvidence() {
        var first = UUID.randomUUID();
        var next = UUID.randomUUID();
        for (int i = 0; i < 12; i++) assertFalse(watch.sample(BOAT, first, i*5, 0, 130-i, 0, false));
        for (int i = 12; i < 17; i++) assertFalse(watch.sample(BOAT, first, i*5, 0, 120, 0, false));
        for (int i = 0; i <= 6; i++) assertEquals(i == 6, watch.sample(BOAT,next,85+i*5,0,121,0,false));
    }

    @Test void storageNeedsRecentClicksAndResetsOnReopen() {
        watch.click(1);
        assertFalse(watch.transferring(1));
        watch.container(true);
        watch.click(2);
        assertTrue(watch.transferring(8));
        assertFalse(watch.transferring(9));
        for (int i = 0; i < 4; i++) assertFalse(watch.sample(CONTAINER,null,i*5,i,70,0,false));
        watch.container(false);
        assertFalse(watch.transferring(6));
        watch.container(true);
        for (int i = 0; i <= 4; i++) assertEquals(i == 4, watch.sample(CONTAINER,null,20+i*5,4+i,70,0,false));
        for (int i = 0; i <= 6; i++) assertFalse(watch.sample(CONTAINER,null,45+i*5,9+i*2,70,0,true));
    }
}
