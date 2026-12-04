package com.openvuture.palvera.launcher.live

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** With an overlay open the launcher switches the display itself; Android lags or switches early. */
internal object OverlayOrientation {

    sealed interface Request {
        /** Android follows the phone as usual. */
        data object Free : Request

        data object Held : Request

        /** The display goes to (or stays at) this clockwise upright angle: 0, 90 or -90. */
        data class At(val upright: Float) : Request
    }

    data class Inputs(
        val levelTurns: Boolean,
        val overlayOpen: Boolean,
        val pictureTurning: Boolean,
        val leavingFrom: Float?,
        val leavingTowards: Float?,
        val hidden: Boolean,
        val keptUpright: Float?,
        val androidDecides: Boolean = false,
    )

    fun decide(inputs: Inputs): Request {
        if (!inputs.levelTurns || !inputs.overlayOpen) {
            return if (inputs.pictureTurning) Request.Held else Request.Free
        }
        if (inputs.leavingFrom != null) {
            // Only between two empty veils: while any content shows, the display holds.
            val towards = inputs.leavingTowards
            return if (inputs.hidden && towards != null) Request.At(towards) else Request.Held
        }
        if (inputs.androidDecides) return Request.Free
        return inputs.keptUpright?.let(Request::At) ?: Request.Held
    }

    /** [Inputs] as [TurnAngle] reports them. */
    fun inputs(): Flow<Inputs> {
        val lean = combine(TurnAngle.sheetLeavingFrom, TurnAngle.sheetLeavingTowards, TurnAngle.overlayHidden, TurnAngle.keptUpright) { from, towards, hidden, kept ->
            Inputs(levelTurns = false, overlayOpen = false, pictureTurning = false, leavingFrom = from, leavingTowards = towards, hidden = hidden, keptUpright = kept)
        }
        return combine(TurnAngle.available, TurnAngle.openSheets, TurnAngle.holdOrientation, TurnAngle.androidDecides, lean) { available, sheets, turning, decides, leaning ->
            leaning.copy(levelTurns = available, overlayOpen = sheets.isNotEmpty(), pictureTurning = turning, androidDecides = decides)
        }
    }
}
