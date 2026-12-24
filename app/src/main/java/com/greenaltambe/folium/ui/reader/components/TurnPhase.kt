package com.greenaltambe.folium.ui.reader.components

/** The gesture can end before either window has drawn or while PixelCopy is in flight. */
internal enum class TurnPhase {
    CAPTURING_SOURCE, NO_SOURCE, MOVING, CAPTURING_DESTINATION, NO_DESTINATION, READY, RETURNING;

    enum class Action { WAIT, MOVE, SETTLE, RESTORE, COMPLETE }

    fun onRelease(finish: Boolean?): Action {
        if (finish == null) return Action.WAIT
        return when (this) {
            CAPTURING_SOURCE -> if (finish) Action.WAIT else Action.COMPLETE
            NO_SOURCE -> if (finish) Action.MOVE else Action.COMPLETE
            MOVING, CAPTURING_DESTINATION, RETURNING -> Action.WAIT
            NO_DESTINATION -> if (finish) Action.COMPLETE else Action.RESTORE
            READY -> Action.SETTLE
        }
    }
}
