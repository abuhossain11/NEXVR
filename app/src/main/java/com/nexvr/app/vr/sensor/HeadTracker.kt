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
import kotlin.math.sqrt

data class SensorCapabilities(
    val hasGyroscope: Boolean,
    val hasRotationVector: Boolean,
    val activeSensorLabel: String
)

/**
 * Gimbal-lock-free 3DoF VR head tracker supporting full 360-degree yaw, pitch, and roll.
 *
 * Uses exact 3D coordinate transformation matrices:
 *   glHead_from_glWorld = R_screenAlign(displayRotation) * R_device_from_androidWorld * Rx(+90°)
 * where:
 *   - Android World = (East, North, Up)
 *   - OpenGL World  = (East, Up, -North)  [+Y up, -Z forward]
 *   - OpenGL Head   = (ScreenRight, ScreenUp, +ScreenNormal) [-Z out back camera]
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

    // Raw gyro integration fallback state (radians)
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
            recenterLocked()
            integratedYaw = 0f
            integratedPitch = 0f
            integratedRoll = 0f
            touchYaw = 0f
            touchPitch = 0f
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
     * Positive yaw = looking right, positive pitch = looking up.
     */
    fun getCurrentAnglesDegrees(): Pair<Float, Float> {
        val mat = FloatArray(16)
        writeRotationOnlyMatrix(mat)
        return extractYawPitchFromViewMatrix(mat)
    }

    /**
     * Writes a pure 4x4 world-to-head rotation matrix (no eye translation) for skybox/UI alignment.
     */
    fun writeRotationOnlyMatrix(outMatrix: FloatArray) {
        val degFactor = 180f / PI.toFloat()
        val tYaw: Float
        val tPitch: Float
        synchronized(lock) {
            tYaw = touchYaw
            tPitch = touchPitch
            val useSensor = headTrackingEnabled && activePrimarySensor != null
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
        if (values.size >= 3) {
            val sqMag = values[0] * values[0] + values[1] * values[1] + values[2] * values[2] +
                (if (values.size >= 4) values[3] * values[3] else 0f)
            if (sqMag < 1e-4f) return
        }
        SensorManager.getRotationMatrixFromVector(rawSensorMatrix, values)
        val computed = FloatArray(16)
        computeWorldToGlHeadMatrix(rawSensorMatrix, displayRotation, computed)

        synchronized(lock) {
            computed.copyInto(currentHeadRotMatrix)
            if (!hasInitialReference) {
                recenterLocked()
            }
        }
    }

    private fun recenterLocked() {
        computeRecenterInverseMatrix(currentHeadRotMatrix, zeroRefInverseMatrix)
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
            integratedPitch = pitch
            integratedRoll = roll
            if (!hasInitialReference) {
                hasInitialReference = true
            }
        }
    }

    companion object {
        /**
         * Converts an Android SensorManager device-to-world 4x4 matrix (where Android world is
         * X=East, Y=North, Z=Up) into an OpenGL world-to-head view rotation matrix (where OpenGL
         * world is X=East, Y=Up, -Z=North and OpenGL head is X=ScreenRight, Y=ScreenUp, -Z=BackCam).
         *
         * Formula: out = R_screenAlign(displayRotation) * transpose(rawDeviceToWorld) * Rx(+90°)
         */
        internal fun computeWorldToGlHeadMatrix(
            rawDeviceToWorld: FloatArray,
            displayRotation: Int,
            outMatrix: FloatArray
        ) {
            // 1. worldToDevice = transpose(rawDeviceToWorld).
            // Android SensorManager returns rawDeviceToWorld in row-major order (entry (r,c) = raw[r*4+c]).
            // Because OpenGL matrices are column-major (entry (r,c) = m[c*4+r]), row-major R occupies the
            // exact same indices as column-major transpose(R), i.e. w2d[c*4+r] = raw[c*4+r].
            val w2d = FloatArray(16)
            rawDeviceToWorld.copyInto(w2d)

            // 2. glWorldToAndroidWorld = Rx(+90 deg):
            //    OpenGL +X (1,0,0) -> (1, 0, 0) East
            //    OpenGL +Y (0,1,0) -> (0, 0, 1) Up
            //    OpenGL -Z (0,0,-1)-> (0, 1, 0) North
            val glToAndroid = floatArrayOf(
                1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f,
                0f, -1f, 0f, 0f,
                0f, 0f, 0f, 1f
            )
            val devFromGlWorld = FloatArray(16)
            multiply4x4(devFromGlWorld, w2d, glToAndroid)

            // 3. R_screenAlign(displayRotation) rotates around device Z so screen-up is +Y_gl
            //    ROTATION_0:   Rz(0)
            //    ROTATION_90:  Rz(+90): (x, y) -> (-y, +x)
            //    ROTATION_180: Rz(180): (x, y) -> (-x, -y)
            //    ROTATION_270: Rz(-90): (x, y) -> (+y, -x)
            val screenAlign = when (displayRotation) {
                Surface.ROTATION_90 -> floatArrayOf(
                    0f, 1f, 0f, 0f,
                    -1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f,
                    0f, 0f, 0f, 1f
                )
                Surface.ROTATION_180 -> floatArrayOf(
                    -1f, 0f, 0f, 0f,
                    0f, -1f, 0f, 0f,
                    0f, 0f, 1f, 0f,
                    0f, 0f, 0f, 1f
                )
                Surface.ROTATION_270 -> floatArrayOf(
                    0f, -1f, 0f, 0f,
                    1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f,
                    0f, 0f, 0f, 1f
                )
                else -> floatArrayOf(
                    1f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f,
                    0f, 0f, 1f, 0f,
                    0f, 0f, 0f, 1f
                )
            }
            multiply4x4(outMatrix, screenAlign, devFromGlWorld)
        }

        private fun multiply4x4(out: FloatArray, a: FloatArray, b: FloatArray) {
            for (c in 0..3) {
                for (r in 0..3) {
                    var sum = 0f
                    for (k in 0..3) {
                        sum += a[k * 4 + r] * b[c * 4 + k]
                    }
                    out[c * 4 + r] = sum
                }
            }
        }

        internal fun computeRecenterInverseMatrix(headMat: FloatArray, outInverse: FloatArray) {
            // Head forward vector in OpenGL world space is (-M[2], -M[6], -M[10])
            val forwardX = -headMat[2]
            val forwardZ = -headMat[10]
            val horizLen = sqrt(forwardX * forwardX + forwardZ * forwardZ)
            if (horizLen > 0.05f) {
                val yawRad = atan2(forwardX, -forwardZ)
                // Ry(-yawRad): maps calibrated forward (0, 0, -1) -> raw forward (sin(yaw), 0, -cos(yaw))
                val c = kotlin.math.cos(-yawRad)
                val s = kotlin.math.sin(-yawRad)
                outInverse[0] = c;  outInverse[4] = 0f; outInverse[8] = s;   outInverse[12] = 0f
                outInverse[1] = 0f; outInverse[5] = 1f; outInverse[9] = 0f;  outInverse[13] = 0f
                outInverse[2] = -s; outInverse[6] = 0f; outInverse[10] = c;  outInverse[14] = 0f
                outInverse[3] = 0f; outInverse[7] = 0f; outInverse[11] = 0f; outInverse[15] = 1f
            } else {
                for (r in 0..3) {
                    for (c in 0..3) {
                        outInverse[c * 4 + r] = headMat[r * 4 + c]
                    }
                }
            }
        }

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
