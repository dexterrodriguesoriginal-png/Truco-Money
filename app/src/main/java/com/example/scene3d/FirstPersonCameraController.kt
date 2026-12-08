package com.example.scene3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * 3D First-Person Camera Controller for the player seated at Seat 0 of the Truco table.
 *
 * Mandatory behaviors enforced:
 * - Starts pointing directly at the player seated in front (yaw = 0°, pitch = -13°).
 * - Horizontal drag gestures on Android (or mouse/keyboard on desktop/web) rotate the camera yaw.
 * - Strictly clamps horizontal rotation to [MIN_YAW_DEG, MAX_YAW_DEG] (-78°..+78°) so the player
 *   remains seated in Seat 0, can see all players seated on the left and right around the table,
 *   and can never spin 360° uncontrollably or clip through the table.
 * - Smooth exponential damping (`step(deltaTimeSeconds)`) guarantees predictable, fluid motion.
 * - Camera position and look-at target are independent of the 2D HUD overlay, keeping the player's
 *   cards and action buttons fixed and easy to reach at all times.
 */
class FirstPersonCameraController(
    initialSensitivityPercent: Int = 100
) {
    companion object {
        const val MIN_YAW_DEG = -78f
        const val MAX_YAW_DEG = 78f
        const val DEFAULT_YAW_DEG = 0f

        const val MIN_PITCH_DEG = -22f
        const val MAX_PITCH_DEG = -2f
        const val DEFAULT_PITCH_DEG = -10f

        const val MIN_SENSITIVITY_PERCENT = 20
        const val MAX_SENSITIVITY_PERCENT = 200

        // Player seated eye position in 3D world space (meters) at Seat 0 (South edge of table)
        const val EYE_X = 0.0f
        const val EYE_Y = 1.26f
        const val EYE_Z = 1.54f

        // Base swipe degrees across full screen width at 100% sensitivity
        private const val BASE_FULL_SWIPE_DEGREES = 130f
        private const val SMOOTHING_SPEED = 14.0f
    }

    var sensitivityPercent: Int = initialSensitivityPercent.coerceIn(MIN_SENSITIVITY_PERCENT, MAX_SENSITIVITY_PERCENT)
        set(value) {
            field = value.coerceIn(MIN_SENSITIVITY_PERCENT, MAX_SENSITIVITY_PERCENT)
        }

    var currentYawDeg: Float = DEFAULT_YAW_DEG
        private set

    var targetYawDeg: Float = DEFAULT_YAW_DEG
        private set

    var currentPitchDeg: Float = DEFAULT_PITCH_DEG
        private set

    var targetPitchDeg: Float = DEFAULT_PITCH_DEG
        private set

    var hasUserDragged: Boolean = false
        private set

    /**
     * Processes a horizontal drag gesture (in pixels) relative to screen width.
     * Dragging left/right smoothly turns the seated player's head around the table.
     */
    fun onHorizontalDrag(deltaX: Float, viewportWidthPx: Float, deltaY: Float = 0f) {
        if (viewportWidthPx <= 0f) return
        val sensitivityScale = sensitivityPercent / 100f
        // Dragging finger right-to-left or left-to-right rotates head toward that side of the table
        val yawDelta = -(deltaX / viewportWidthPx) * BASE_FULL_SWIPE_DEGREES * sensitivityScale
        targetYawDeg = (targetYawDeg + yawDelta).coerceIn(MIN_YAW_DEG, MAX_YAW_DEG)

        if (deltaY != 0f) {
            val pitchDelta = -(deltaY / viewportWidthPx) * 35f * sensitivityScale
            targetPitchDeg = (targetPitchDeg + pitchDelta).coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)
        }

        if (kotlin.math.abs(deltaX) > 1.5f) {
            hasUserDragged = true
        }
    }

    /**
     * Keyboard / discrete step rotation for desktop/web parity (A/D or Left/Right arrow keys).
     */
    fun nudgeHorizontal(degrees: Float) {
        val sensitivityScale = sensitivityPercent / 100f
        targetYawDeg = (targetYawDeg + degrees * sensitivityScale).coerceIn(MIN_YAW_DEG, MAX_YAW_DEG)
        hasUserDragged = true
    }

    /**
     * Resets the camera to look directly at the player seated in front (0° yaw).
     */
    fun resetToFront() {
        targetYawDeg = DEFAULT_YAW_DEG
        targetPitchDeg = DEFAULT_PITCH_DEG
    }

    /**
     * Advances smooth exponential interpolation per render frame.
     */
    fun step(deltaTimeSeconds: Float) {
        val clampedDt = deltaTimeSeconds.coerceIn(0.001f, 0.1f)
        val alpha = 1f - exp(-SMOOTHING_SPEED * clampedDt)
        currentYawDeg += (targetYawDeg - currentYawDeg) * alpha
        currentPitchDeg += (targetPitchDeg - currentPitchDeg) * alpha

        currentYawDeg = currentYawDeg.coerceIn(MIN_YAW_DEG, MAX_YAW_DEG)
        currentPitchDeg = currentPitchDeg.coerceIn(MIN_PITCH_DEG, MAX_PITCH_DEG)
    }

    /**
     * Computes the 3D Look-At target point `(targetX, targetY, targetZ)` from the seated player's eyes.
     * At yaw = 0°, the camera points straight across the table along -Z (`(0, ~0.85, -0.35)`).
     * At negative yaw (-78°), the camera looks at the left-side seats.
     * At positive yaw (+78°), the camera looks at the right-side seats.
     */
    fun computeLookAtTarget(lookDistance: Float = 2.4f): FloatArray {
        val yawRad = (currentYawDeg * PI / 180.0).toFloat()
        val pitchRad = (currentPitchDeg * PI / 180.0).toFloat()

        val dirX = sin(yawRad) * cos(pitchRad)
        val dirY = sin(pitchRad)
        val dirZ = -cos(yawRad) * cos(pitchRad)

        return floatArrayOf(
            EYE_X + dirX * lookDistance,
            EYE_Y + dirY * lookDistance,
            EYE_Z + dirZ * lookDistance
        )
    }

    /**
     * Human-readable label of where the player is currently looking around the table.
     */
    fun getGazeSectorLabelPt(): String {
        return when {
            currentYawDeg < -42f -> "Olhando à Esquerda"
            currentYawDeg < -15f -> "Olhando Frente-Esquerda"
            currentYawDeg > 42f -> "Olhando à Direita"
            currentYawDeg > 15f -> "Olhando Frente-Direita"
            else -> "Visão Frontal (Frente da Mesa)"
        }
    }
}
