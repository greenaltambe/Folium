package com.greenaltambe.folium.ui.reader.components

import com.greenaltambe.folium.ui.reader.components.TurnPhase.*
import com.greenaltambe.folium.ui.reader.components.TurnPhase.Action.*
import org.junit.Assert.assertEquals
import org.junit.Test

class TurnPhaseTest {
    @Test fun flickWaitsForBothFrames() {
        for (phase in listOf(CAPTURING_SOURCE, MOVING, CAPTURING_DESTINATION)) {
            assertEquals(WAIT, phase.onRelease(true))
        }
        assertEquals(SETTLE, READY.onRelease(true))
    }

    @Test fun failedSourceCaptureNeverCommitsAnUndecidedSwipe() {
        assertEquals(WAIT, NO_SOURCE.onRelease(null))
        assertEquals(COMPLETE, NO_SOURCE.onRelease(false))
        assertEquals(MOVE, NO_SOURCE.onRelease(true))
    }

    @Test fun failedDestinationCaptureKeepsTheCoverUntilRelease() {
        assertEquals(WAIT, NO_DESTINATION.onRelease(null))
        assertEquals(RESTORE, NO_DESTINATION.onRelease(false))
        assertEquals(COMPLETE, NO_DESTINATION.onRelease(true))
    }

    @Test fun cancellationWaitsForOutstandingMovement() {
        assertEquals(COMPLETE, CAPTURING_SOURCE.onRelease(false))
        assertEquals(WAIT, MOVING.onRelease(false))
        assertEquals(WAIT, CAPTURING_DESTINATION.onRelease(false))
        assertEquals(SETTLE, READY.onRelease(false))
        assertEquals(WAIT, RETURNING.onRelease(false))
    }
}
