package com.nexvr.app.vr.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.Matrix
import android.view.Surface
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class SensorCapabilities(
    val hasGyroscope: Boolean,
    val hasRotationVector: Boolean,
    val activeSensorLabel: String
)

/**
 * Gimbal-lock-free 3DoF VR head tracker supporting full 360-degree yaw, pitch, and roll.
 *
 * Uses full 3D rotation matrices (world-to-head) rather than Euler pitch+offset arithmetic so
 * looking steeply up/down or turning 360° never flips axes or hits gimbal lock.
 * Automatically falls back to integrated gyroscope, accelerometer tilt, or touch pan.
 */
class HeadTracker(context: Context) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val gameRotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val gyroSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val activePrimarySensor: Sensor? =
        gameRotationSensor ?: rotationSensor ?: gyroSensor ?: accelSensor

    val capabilities: SensorCapabilities = SensorCapabilities(
        hasGyroscope = gyroSensor != null || gameRotationSensor != null || rotationSensor != null,
        hasRotationVector = gameRotationSensor != null || rotationSensor != null,
        activeSensorLabel = when {
            gameRotationSensor != null -> "Game Rotation Vector (6-Axis Fusion)"
            rotationSensor != null -> "Rotation Vector (9-Axis Fusion)"
            gyroSensor != null -> "Hardware Gyroscope (Integrated)"
            accelSensor != null -> "Accelerometer Tilt + Touch Pan (No Gyro)"
            else -> "Touch Pan Only (No Motion Sensors)"
        }
    )

    private val lock = Any()
    private var isListening = false

    @Volatile
    var headTrackingEnabled: Boolean = true

    @Volatile
    var sensitivity: Float = 1.0f

    /** Explicit display rotation updated by the active Activity's DisplayListener. */
    @Volatile
    var displayRotation: Int = Surface.ROTATION_90

    // World-to-head rotation matrices (column-major 4x4 OpenGL format)
    private val currentHeadRotMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val zeroRefInverseMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val relativeHeadMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private var hasInitialReference = false

    // Scratch buffers for sensor math (guarded by lock)
    private val rawSensorMatrix = FloatArray(16)
    private val uprightMatrix = FloatArray(16)
    private val screenAlignMatrix = FloatArray(16)
    private val tmpMatrixA = FloatArray(16)

    // Raw gyro integration fallback state (radians)
    private var lastGyroTimestampNs = 0L
    private var integratedYaw = 0f
    private var integratedPitch = 0f
    private var integratedRoll = 0f

    // Accelerometer low-pass tilt fallback
    private val accelFiltered = FloatArray(3)
    private var accelInitialized = false
    private var accelPitch = 0f
    private var accelRoll = 0f

    // Manual touch drag look offsets (in radians)
    private var touchYaw = 0f
    private var touchPitch = 0f

    fun start() {
        synchronized(lock) {
            if (isListening || activePrimarySensor == null) return
            lastGyroTimestampNs = 0L
            sensorManager.registerListener(
                this,
                activePrimarySensor,
                SensorManager.SENSOR_DELAY_GAME
            )
            isListening = true
        }
    }

    fun stop() {
        synchronized(lock) {
            if (!isListening) return
            sensorManager.unregisterListener(this)
            isListening = false
            lastGyroTimestampNs = 0L
        }
    }

    fun recenter() {
        synchronized(lock) {
            // Capture current yaw-only horizontal forward direction as the new forward reference
            // while keeping gravity horizon level (prevents tilted horizon after recentering).
            val forwardX = -currentHeadRotMatrix[2]
            val forwardZ = -currentHeadRotMatrix[10]
            val horizLen = sqrt(forwardX * forwardX + forwardZ * forwardZ)
            if (horizLen > 0.05f) {
                val yaw = atan2(forwardX, -forwardZ)
                Matrix.setIdentityM(zeroRefInverseMatrix, 0)
                Matrix.rotateM(zeroRefInverseMatrix, 0, yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
            } else {
                Matrix.transposeM(zeroRefInverseMatrix, 0, currentHeadRotMatrix, 0)
            }
            integratedYaw = 0f
            integratedPitch = 0f
            integratedRoll = 0f
            touchYaw = 0f
            touchPitch = 0f
            hasInitialReference = true
        }
    }

    fun applyTouchDelta(deltaXRad: Float, deltaYRad: Float) {
        synchronized(lock) {
            touchYaw += deltaXRad
            touchPitch = (touchPitch + deltaYRad).coerceIn(-1.48f, 1.48f)
        }
    }

    /**
     * Returns continuous (yawDeg, pitchDeg) relative to the calibrated forward direction.
     */
    fun getCurrentAnglesDegrees(): Pair<Float, Float> {
        val mat = FloatArray(16)
        writeRotationOnlyMatrix(mat)
        // World forward vector in head space is column 2 negated: (-mat[2], -mat[6], -mat[10])
        // Head forward vector in world space is row 2 negated: (-mat[2], -mat[6], -mat[10])?
        // Since mat transforms world -> head, head forward (0,0,-1) in world = mat^T * (0,0,-1) = (-mat[2], -mat[6], -mat[10])
        val fx = -mat[2]
        val fy = -mat[6]
        val fz = -mat[10]
        val yawDeg = atan2(fx, -fz) * (180f / PI.toFloat())
        val pitchDeg = asin(fy.coerceIn(-1f, 1f)) * (180f / PI.toFloat())
        return yawDeg to pitchDeg
    }

    /**
     * Writes a pure 4x4 world-to-head rotation matrix (no eye translation) for skybox/UI alignment.
     */
    fun writeRotationOnlyMatrix(outMatrix: FloatArray) {
        val degFactor = 180f / PI.toFloat()
        val tYaw: Float
        val tPitch: Float
        val useSensor: Boolean
        synchronized(lock) {
            tYaw = touchYaw
            tPitch = touchPitch
            useSensor = headTrackingEnabled && activePrimarySensor != null
            if (useSensor) {
                if (gameRotationSensor != null || rotationSensor != null) {
                    Matrix.multiplyMM(relativeHeadMatrix, 0, currentHeadRotMatrix, 0, zeroRefInverseMatrix, 0)
                } else {
                    Matrix.setIdentityM(relativeHeadMatrix, 0)
                    Matrix.rotateM(relativeHeadMatrix, 0, -integratedRoll * degFactor, 0f, 0f, 1f)
                    Matrix.rotateM(relativeHeadMatrix, 0, -integratedPitch * degFactor, 1f, 0f, 0f)
                    Matrix.rotateM(relativeHeadMatrix, 0, -integratedYaw * degFactor, 0f, 1f, 0f)
                }
                relativeHeadMatrix.copyInto(outMatrix)
            } else {
                Matrix.setIdentityM(outMatrix, 0)
            }
        }

        // Apply optional manual touch pan on top
        if (kotlin.math.abs(tPitch) > 1e-4f || kotlin.math.abs(tYaw) > 1e-4f) {
            val touchMat = FloatArray(16)
            Matrix.setIdentityM(touchMat, 0)
            Matrix.rotateM(touchMat, 0, -tPitch * degFactor, 1f, 0f, 0f)
            Matrix.rotateM(touchMat, 0, -tYaw * degFactor, 0f, 1f, 0f)
            val combined = FloatArray(16)
            Matrix.multiplyMM(combined, 0, touchMat, 0, outMatrix, 0)
            combined.copyInto(outMatrix)
        }
    }

    fun writeViewMatrix(outViewMatrix: FloatArray, eyeOffsetMeters: Float) {
        val rotOnly = FloatArray(16)
        writeRotationOnlyMatrix(rotOnly)
        val eyeTrans = FloatArray(16)
        Matrix.setIdentityM(eyeTrans, 0)
        Matrix.translateM(eyeTrans, 0, -eyeOffsetMeters, 0f, 0f)
        Matrix.multiplyMM(outViewMatrix, 0, eyeTrans, 0, rotOnly, 0)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> handleRotationVector(event.values)
            Sensor.TYPE_GYROSCOPE -> handleRawGyro(event.values, event.timestamp)
            Sensor.TYPE_ACCELEROMETER -> handleAccelerometerTilt(event.values)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun handleRotationVector(values: FloatArray) {
        // Android rotation vector yields device-to-world matrix; transpose gives world-to-device.
        SensorManager.getRotationMatrixFromVector(rawSensorMatrix, values)
        Matrix.transposeM(tmpMatrixA, 0, rawSensorMatrix, 0)

        // When phone is held upright in VR viewer, rotate around X by +90 deg so the rear camera
        // (-Z in OpenGL view) aligns with looking horizontally forward into the world.
        Matrix.setIdentityM(uprightMatrix, 0)
        Matrix.rotateM(uprightMatrix, 0, 90f, 1f, 0f, 0f)

        // Compensate for display rotation (landscape-left 90°, landscape-right 270°, portrait 0°, 180°)
        val rollCompDeg = when (displayRotation) {
            Surface.ROTATION_90 -> -90f
            Surface.ROTATION_180 -> 180f
            Surface.ROTATION_270 -> 90f
            else -> 0f
        }
        Matrix.setIdentityM(screenAlignMatrix, 0)
        if (rollCompDeg != 0f) {
            Matrix.rotateM(screenAlignMatrix, 0, rollCompDeg, 0f, 0f, 1f)
        }

        // head = screenAlign * upright * worldToDevice
        val step1 = FloatArray(16)
        Matrix.multiplyMM(step1, 0, uprightMatrix, 0, tmpMatrixA, 0)

        synchronized(lock) {
            Matrix.multiplyMM(currentHeadRotMatrix, 0, screenAlignMatrix, 0, step1, 0)
            if (!hasInitialReference) {
                recenterLocked()
            }
        }
    }

    private fun recenterLocked() {
        val forwardX = -currentHeadRotMatrix[2]
        val forwardZ = -currentHeadRotMatrix[10]
        val horizLen = sqrt(forwardX * forwardX + forwardZ * forwardZ)
        if (horizLen > 0.05f) {
            val yaw = atan2(forwardX, -forwardZ)
            Matrix.setIdentityM(zeroRefInverseMatrix, 0)
            Matrix.rotateM(zeroRefInverseMatrix, 0, yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
        } else {
            Matrix.transposeM(zeroRefInverseMatrix, 0, currentHeadRotMatrix, 0)
        }
        hasInitialReference = true
    }

    private fun handleRawGyro(values: FloatArray, timestampNs: Long) {
        if (lastGyroTimestampNs == 0L) {
            lastGyroTimestampNs = timestampNs
            return
        }
        val dt = ((timestampNs - lastGyroTimestampNs) * 1e-9f).coerceIn(0f, 0.1f)
        lastGyroTimestampNs = timestampNs

        val (gx, gy, gz) = mapGyroAxesForDisplay(values, displayRotation)
        val deadzone = 0.008f
        val scale = sensitivity.coerceIn(0.3f, 2.5f)
        val dPitch = if (kotlin.math.abs(gx) > deadzone) gx * dt * scale else 0f
        val dYaw = if (kotlin.math.abs(gy) > deadzone) gy * dt * scale else 0f
        val dRoll = if (kotlin.math.abs(gz) > deadzone) gz * dt * scale else 0f

        synchronized(lock) {
            integratedYaw = wrapAngle(integratedYaw + dYaw)
            integratedPitch = (integratedPitch + dPitch).coerceIn(-1.48f, 1.48f)
            integratedRoll = (integratedRoll + dRoll * 0.4f).coerceIn(-0.6f, 0.6f)
            hasInitialReference = true
        }
    }

    private fun handleAccelerometerTilt(values: FloatArray) {
        val alpha = 0.15f
        if (!accelInitialized) {
            values.copyInto(accelFiltered, endIndex = 3)
            accelInitialized = true
        } else {
            for (i in 0..2) {
                accelFiltered[i] = accelFiltered[i] + alpha * (values[i] - accelFiltered[i])
            }
        }
        val norm = sqrt(
            accelFiltered[0] * accelFiltered[0] +
                accelFiltered[1] * accelFiltered[1] +
                accelFiltered[2] * accelFiltered[2]
        ).coerceAtLeast(0.01f)

        val ax = accelFiltered[0] / norm
        val ay = accelFiltered[1] / norm
        val az = accelFiltered[2] / norm

        val pitch = asin(az.coerceIn(-1f, 1f))
        val roll = atan2(ax, ay) * 0.25f

        synchronized(lock) {
            accelPitch = pitch
            accelRoll = roll
            integratedPitch = pitch
            integratedRoll = roll
            if (!hasInitialReference) {
                hasInitialReference = true
            }
        }
    }

    companion object {
        internal fun mapGyroAxesForDisplay(values: FloatArray, rotation: Int): Triple<Float, Float, Float> {
            return when (rotation) {
                Surface.ROTATION_90 -> Triple(-values[1], values[0], values[2])
                Surface.ROTATION_270 -> Triple(values[1], -values[0], values[2])
                Surface.ROTATION_180 -> Triple(-values[0], -values[1], values[2])
                else -> Triple(values[0], values[1], values[2])
            }
        }

        internal fun wrapAngle(angle: Float): Float {
            var a = angle
            val twoPi = 2f * PI.toFloat()
            while (a > PI.toFloat()) a -= twoPi
            while (a < -PI.toFloat()) a += twoPi
            return a
        }

        /**
         * Pure helper for unit-testing world-to-head forward vector extraction from a 4x4 matrix.
         */
        internal fun extractYawPitchFromViewMatrix(viewMatrix: FloatArray): Pair<Float, Float> {
            val fx = -viewMatrix[2]
            val fy = -viewMatrix[6]
            val fz = -viewMatrix[10]
            val yawDeg = atan2(fx, -fz) * (180f / PI.toFloat())
            val pitchDeg = asin(fy.coerceIn(-1f, 1f)) * (180f / PI.toFloat())
            return yawDeg to pitchDeg
        }
    }
}
