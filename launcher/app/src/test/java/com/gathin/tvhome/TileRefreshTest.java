package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TileRefreshTest {

    @Test
    public void coldStartRebuildsThenOrdinaryReturnOnlyRefocuses() {
        TileRefresh refresh = new TileRefresh();
        refresh.onStart();
        assertEquals(TileRefresh.Action.REBUILD, refresh.onResume(false));
        assertEquals(TileRefresh.Action.NOTHING, refresh.onResume(false));

        refresh.onStop();
        refresh.onStart();
        assertEquals(TileRefresh.Action.REFOCUS, refresh.onResume(false));
        assertEquals(TileRefresh.Action.NOTHING, refresh.onResume(false));
    }

    @Test
    public void onHomeAgainRequestsRefocusWithoutRebuilding() {
        TileRefresh refresh = new TileRefresh();
        refresh.onStart();
        refresh.onResume(false);

        refresh.onHomeAgain();
        assertEquals(TileRefresh.Action.REFOCUS, refresh.onResume(false));
    }

    @Test
    public void backgroundPackageChangesCoalesceIntoSingleRebuild() {
        TileRefresh refresh = new TileRefresh();
        refresh.onStart();
        refresh.onResume(false);

        refresh.onStop();
        assertFalse(refresh.onPackagesChanged());
        assertFalse(refresh.onPackagesChanged());

        refresh.onStart();
        assertEquals(TileRefresh.Action.REBUILD, refresh.onResume(false));
        assertEquals(TileRefresh.Action.NOTHING, refresh.onResume(false));
    }

    @Test
    public void foregroundPackageChangeAndInvalidateTriggerRebuild() {
        TileRefresh refresh = new TileRefresh();
        refresh.onStart();
        refresh.onResume(false);

        assertTrue(refresh.onPackagesChanged());

        refresh.onStop();
        refresh.invalidate();
        refresh.onStart();
        assertEquals(TileRefresh.Action.REBUILD, refresh.onResume(false));

        refresh.onStop();
        refresh.onStart();
        assertEquals(TileRefresh.Action.REBUILD, refresh.onResume(true));
    }
}
