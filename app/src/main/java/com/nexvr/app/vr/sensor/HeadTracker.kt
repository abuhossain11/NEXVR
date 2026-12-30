package com.nexvr.app.vr.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.Matrix
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

data class SensorCapabilities(
    val hasGyroscope: Boolean,
    val hasRotationVector: Boolean,
    val activeSensorLabel: String
)

/**
 * Low-latency 3DoF VR head tracker with automatic fallback when a phone has no hardware gyroscope.
 * Supports sensitivity scaling, display-rotation axis remapping, recentering, and touch drag look.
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
            gameRotationSensor != null -> "Game Rotation Vector (Gyro + Accel)"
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

    // Euler angles in radians
    private var sensorYaw = 0f
    private var sensorPitch = 0f
    private var sensorRoll = 0f

    private var baseYaw = 0f
    private var basePitch = 0f
    private var hasInitialReference = false

    // Raw gyro integration fallback state
    private var lastGyroTimestampNs = 0L
    private var integratedYaw = 0f
    private var integratedPitch = 0f
    private var integratedRoll = 0f

    // Accelerometer low-pass tilt fallback
    private val accelFiltered = FloatArray(3)
    private var accelInitialized = false

    // Manual touch drag look offsets (in radians)
    private var touchYaw = 0f
    private var touchPitch = 0f

    private val rawRotMatrix = FloatArray(16)
    private val remappedRotMatrix = FloatArray(16)
    private val orientationAngles = FloatArray(3)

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
            baseYaw = sensorYaw
            basePitch = sensorPitch
            touchYaw = 0f
            touchPitch = 0f
            hasInitialReference = true
        }
    }

    fun applyTouchDelta(deltaXRad: Float, deltaYRad: Float) {
        synchronized(lock) {
            touchYaw += deltaXRad
            touchPitch = (touchPitch + deltaYRad).coerceIn(-1.45f, 1.45f)
        }
    }

    fun getCurrentAnglesDegrees(): Pair<Float, Float> {
        synchronized(lock) {
            val yaw = computeEffectiveYaw() * (180f / PI.toFloat())
            val pitch = computeEffectivePitch() * (180f / PI.toFloat())
            return yaw to pitch
        }
    }

    fun writeViewMatrix(outViewMatrix: FloatArray, eyeOffsetMeters: Float) {
        val yaw: Float
        val pitch: Float
        val roll: Float
        synchronized(lock) {
            if (headTrackingEnabled && activePrimarySensor != null) {
                yaw = computeEffectiveYaw()
                pitch = computeEffectivePitch()
                roll = (sensorRoll * sensitivity.coerceIn(0.3f, 1.3f)).coerceIn(-0.6f, 0.6f)
            } else {
                yaw = touchYaw
                pitch = touchPitch
                roll = 0f
            }
        }

        Matrix.setIdentityM(outViewMatrix, 0)
        // Translate eye laterally for IPD stereo separation
        Matrix.translateM(outViewMatrix, 0, -eyeOffsetMeters, 0f, 0f)
        // Apply head orientation: roll around Z, pitch around X, yaw around Y
        val degFactor = 180f / PI.toFloat()
        Matrix.rotateM(outViewMatrix, 0, -roll * degFactor, 0f, 0f, 1f)
        Matrix.rotateM(outViewMatrix, 0, -pitch * degFactor, 1f, 0f, 0f)
        Matrix.rotateM(outViewMatrix, 0, -yaw * degFactor, 0f, 1f, 0f)
    }

    private fun computeEffectiveYaw(): Float {
        val delta = wrapAngle(sensorYaw - baseYaw)
        return delta * sensitivity + touchYaw
    }

    private fun computeEffectivePitch(): Float {
        val delta = sensorPitch - basePitch
        return (delta * sensitivity + touchPitch).coerceIn(-1.48f, 1.48f)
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
        SensorManager.getRotationMatrixFromVector(rawRotMatrix, values)
        val (axisX, axisY) = getRemappedAxes()
        SensorManager.remapCoordinateSystem(rawRotMatrix, axisX, axisY, remappedRotMatrix)
        SensorManager.getOrientation(remappedRotMatrix, orientationAngles)

        // When phone is held upright in VR viewer, remap Z-axis orientation relative to horizon:
        // orientationAngles[0] = azimuth (yaw), [1] = pitch, [2] = roll
        val azimuth = -orientationAngles[0]
        // Compute vertical look pitch relative to upright phone plane
        val pitchFromUp = -(orientationAngles[1] + (PI.toFloat() * 0.5f))
        val clampedPitch = pitchFromUp.coerceIn(-1.5f, 1.5f)
        val roll = orientationAngles[2]

        synchronized(lock) {
            sensorYaw = azimuth
            sensorPitch = clampedPitch
            sensorRoll = roll * 0.35f
            if (!hasInitialReference) {
                baseYaw = sensorYaw
                basePitch = sensorPitch
                hasInitialReference = true
            }
        }
    }

    private fun handleRawGyro(values: FloatArray, timestampNs: Long) {
        if (lastGyroTimestampNs == 0L) {
            lastGyroTimestampNs = timestampNs
            return
        }
        val dt = ((timestampNs - lastGyroTimestampNs) * 1e-9f).coerceIn(0f, 0.1f)
        lastGyroTimestampNs = timestampNs

        // Adjust gyro axes for landscape vs portrait orientation
        val rot = currentDisplayRotation()
        val gx: Float
        val gy: Float
        val gz: Float
        when (rot) {
            Surface.ROTATION_90 -> {
                gx = -values[1]
                gy = values[0]
                gz = values[2]
            }
            Surface.ROTATION_270 -> {
                gx = values[1]
                gy = -values[0]
                gz = values[2]
            }
            Surface.ROTATION_180 -> {
                gx = -values[0]
                gy = -values[1]
                gz = values[2]
            }
            else -> {
                gx = values[0]
                gy = values[1]
                gz = values[2]
            }
        }

        // Ignore tiny sensor noise floor
        val deadzone = 0.008f
        val dPitch = if (kotlin.math.abs(gx) > deadzone) gx * dt else 0f
        val dYaw = if (kotlin.math.abs(gy) > deadzone) gy * dt else 0f
        val dRoll = if (kotlin.math.abs(gz) > deadzone) gz * dt else 0f

        synchronized(lock) {
            integratedYaw = wrapAngle(integratedYaw + dYaw)
            integratedPitch = (integratedPitch + dPitch).coerceIn(-1.45f, 1.45f)
            integratedRoll = (integratedRoll + dRoll * 0.25f).coerceIn(-0.4f, 0.4f)
            sensorYaw = integratedYaw
            sensorPitch = integratedPitch
            sensorRoll = integratedRoll
            if (!hasInitialReference) {
                baseYaw = sensorYaw
                basePitch = sensorPitch
                hasInitialReference = true
            }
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
        val norm = kotlin.math.sqrt(
            accelFiltered[0] * accelFiltered[0] +
                accelFiltered[1] * accelFiltered[1] +
                accelFiltered[2] * accelFiltered[2]
        ).coerceAtLeast(0.01f)

        val ax = accelFiltered[0] / norm
        val ay = accelFiltered[1] / norm
        val az = accelFiltered[2] / norm

        val pitch = asin(az.coerceIn(-1f, 1f))
        val roll = atan2(ax, ay) * 0.2f

        synchronized(lock) {
            sensorPitch = pitch
            sensorRoll = roll
            if (!hasInitialReference) {
                basePitch = sensorPitch
                baseYaw = 0f
                hasInitialReference = true
            }
        }
    }

    private fun getRemappedAxes(): Pair<Int, Int> {
        return when (currentDisplayRotation()) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Z
        }
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayRotation(): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                appContext.display?.rotation ?: Surface.ROTATION_90
            } else {
                val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                wm.defaultDisplay?.rotation ?: Surface.ROTATION_90
            }
        } catch (_: Exception) {
            Surface.ROTATION_90
        }
    }

    private fun wrapAngle(angle: Float): Float {
        var a = angle
        val twoPi = 2f * PI.toFloat()
        while (a > PI.toFloat()) a -= twoPi
        while (a < -PI.toFloat()) a += twoPi
        return a
    }
}
