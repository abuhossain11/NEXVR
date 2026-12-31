package com.nexvr.app.ui.mr

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nexvr.app.data.model.RoomEnvironment
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurface
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Floating 360° circular scene picker with "Start in a scene" toggle and radial scene nodes
 * surrounding the center Passthrough ("My Room") orb.
 */
@Composable
fun SpatialCircularScenePicker(
    activeEnvironment: RoomEnvironment,
    startInScene: Boolean,
    onSelectEnvironment: (RoomEnvironment) -> Unit,
    onToggleStartInScene: (Boolean) -> Unit
) {
    val gradients = mapOf(
        RoomEnvironment.MY_ROOM to listOf(Color(0xFF475569), Color(0xFF1E293B)),
        RoomEnvironment.MOUNTAIN_SUNSET to listOf(Color(0xFFF97316), Color(0xFF311B4B)),
        RoomEnvironment.SNOW_FOREST to listOf(Color(0xFF93C5FD), Color(0xFF1E3A5F)),
        RoomEnvironment.STARRY_NIGHT to listOf(Color(0xFF1E293B), Color(0xFF050814)),
        RoomEnvironment.VENICE to listOf(Color(0xFFFB7185), Color(0xFF1D3557)),
        RoomEnvironment.CLOUDY_HILLS to listOf(Color(0xFF86EFAC), Color(0xFF1E4620)),
        RoomEnvironment.SKY_MIRROR to listOf(Color(0xFF38BDF8), Color(0xFF0F294E))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("360° Circular Scene Picker", style = MaterialTheme.typography.titleMedium, color = NexCyan)
                Text("Active: ${activeEnvironment.label}", fontSize = 10.sp, color = NexTextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Start in a scene", fontSize = 10.sp, color = NexTextPrimary)
                Switch(
                    checked = startInScene,
                    onCheckedChange = onToggleStartInScene,
                    colors = SwitchDefaults.colors(checkedThumbColor = NexBlack, checkedTrackColor = NexCyan)
                )
            }
        }

        // Radial circular ring of 6 360° scenes + central Passthrough node
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val density = LocalDensity.current
            val minDimPx = with(density) { minOf(maxWidth, maxHeight).toPx() }
            val ringRadiusPx = minDimPx * 0.34f
            val nodeDiameterDp = 56.dp
            val nodeRadiusPx = with(density) { nodeDiameterDp.toPx() * 0.5f }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                drawCircle(
                    color = NexCyan.copy(alpha = 0.28f),
                    radius = ringRadiusPx,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
            }

            // Center orb: My Room (Passthrough)
            val centerSelected = activeEnvironment == RoomEnvironment.MY_ROOM
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSelectEnvironment(RoomEnvironment.MY_ROOM) }
            ) {
                Surface(
                    shape = CircleShape,
                    border = BorderStroke(if (centerSelected) 2.5.dp else 1.2.dp, if (centerSelected) NexCyan else NexBorder),
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.radialGradient(gradients[RoomEnvironment.MY_ROOM]!!)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = "My Room", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                }
                Text(
                    "My Room",
                    fontSize = 9.sp,
                    fontWeight = if (centerSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (centerSelected) NexCyan else NexTextPrimary
                )
            }

            // Surrounding 6 immersive 360° scenes arranged evenly in a circle
            val scenes = RoomEnvironment.VIRTUAL_SCENES
            val centerPxX = with(density) { maxWidth.toPx() * 0.5f }
            val centerPxY = with(density) { maxHeight.toPx() * 0.5f }
            scenes.forEachIndexed { idx, env ->
                val angle = (-PI / 2.0) + (2.0 * PI * idx / scenes.size.toDouble())
                val ox = (centerPxX + cos(angle).toFloat() * ringRadiusPx - nodeRadiusPx).roundToInt()
                val oy = (centerPxY + sin(angle).toFloat() * ringRadiusPx - nodeRadiusPx).roundToInt()
                val selected = activeEnvironment == env
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { IntOffset(ox, oy) }
                        .width(nodeDiameterDp + 16.dp)
                        .clickable { onSelectEnvironment(env) }
                ) {
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(if (selected) 2.5.dp else 1.2.dp, if (selected) NexCyan else NexBorder),
                        modifier = Modifier.size(nodeDiameterDp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(gradients[env] ?: listOf(NexSurface, NexBlack)))
                        )
                    }
                    Text(
                        text = env.label,
                        fontSize = 8.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) NexCyan else NexTextPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Floating Compass & GPS widget using real Android hardware magnetometer/rotation-vector
 * and LocationManager GPS coordinates (when runtime permission is granted).
 */
@SuppressLint("MissingPermission")
@Composable
fun SpatialCompassGpsApp(
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit
) {
    val context = LocalContext.current
    var azimuthDeg by remember { mutableFloatStateOf(0f) }
    var pitchDeg by remember { mutableFloatStateOf(0f) }
    var gpsLocation by remember { mutableStateOf<Location?>(null) }
    var sensorLabel by remember { mutableStateOf("Reading sensors...") }

    DisposableEffect(context) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotVec = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val gravity = FloatArray(3)
        val geomag = FloatArray(3)
        var hasGrav = false
        var hasMag = false
        val rotMat = FloatArray(9)
        val orient = FloatArray(3)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                        SensorManager.getOrientation(rotMat, orient)
                        azimuthDeg = ((orient[0] * 180f / PI.toFloat()) + 360f) % 360f
                        pitchDeg = orient[1] * 180f / PI.toFloat()
                        sensorLabel = "Rotation Vector Sensor"
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        event.values.copyInto(gravity, endIndex = 3)
                        hasGrav = true
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        event.values.copyInto(geomag, endIndex = 3)
                        hasMag = true
                    }
                }
                if (rotVec == null && hasGrav && hasMag) {
                    if (SensorManager.getRotationMatrix(rotMat, null, gravity, geomag)) {
                        SensorManager.getOrientation(rotMat, orient)
                        azimuthDeg = ((orient[0] * 180f / PI.toFloat()) + 360f) % 360f
                        pitchDeg = orient[1] * 180f / PI.toFloat()
                        sensorLabel = "Accelerometer + Magnetometer"
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotVec != null) {
            sm.registerListener(listener, rotVec, SensorManager.SENSOR_DELAY_UI)
        } else {
            if (accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
            if (mag != null) sm.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
            if (accel == null && mag == null) sensorLabel = "No compass sensor on device"
        }

        onDispose { sm.unregisterListener(listener) }
    }

    DisposableEffect(context, hasLocationPermission) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val permOk = hasLocationPermission ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

        if (!permOk) {
            return@DisposableEffect onDispose { }
        }

        gpsLocation = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }

        val locListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                gpsLocation = location
            }
            @Deprecated("Deprecated in Android API")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        runCatching {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2500L, 2f, locListener)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3500L, 5f, locListener)
            }
        }
        onDispose { runCatching { lm.removeUpdates(locListener) } }
    }

    val cardinal = when (((azimuthDeg + 22.5f) % 360f).toInt() / 45) {
        0 -> "N"
        1 -> "NE"
        2 -> "E"
        3 -> "SE"
        4 -> "S"
        5 -> "SW"
        6 -> "W"
        else -> "NW"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = NexCyan, modifier = Modifier.size(18.dp))
                Text("Compass & GPS", style = MaterialTheme.typography.titleMedium, color = NexCyan)
            }
            Text(
                text = "${azimuthDeg.toInt()}° $cardinal",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                color = NexTextPrimary
            )
        }

        // Visual 360° Compass Dial
        Canvas(
            modifier = Modifier
                .size(120.dp)
        ) {
            val r = size.minDimension * 0.45f
            val c = center
            drawCircle(NexBlack, radius = r, center = c)
            drawCircle(NexCyan.copy(alpha = 0.65f), radius = r, center = c, style = Stroke(width = 3f))

            // North needle points opposite azimuth
            val needleRad = (-azimuthDeg - 90f) * (PI.toFloat() / 180f)
            val tipN = Offset(c.x + cos(needleRad) * (r * 0.78f), c.y + sin(needleRad) * (r * 0.78f))
            val tipS = Offset(c.x - cos(needleRad) * (r * 0.52f), c.y - sin(needleRad) * (r * 0.52f))
            drawLine(NexError, c, tipN, strokeWidth = 6f, cap = StrokeCap.Round)
            drawLine(NexTextSecondary, c, tipS, strokeWidth = 4f, cap = StrokeCap.Round)
            drawCircle(Color.White, radius = 5f, center = c)
        }

        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(sensorLabel, fontSize = 9.5.sp, color = NexTextMuted)
                Text(
                    "Pitch Tilt: ${String.format(Locale.US, "%+.1f°", pitchDeg)}",
                    fontSize = 11.sp,
                    color = NexCyan
                )
            }
        }

        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = if (gpsLocation != null) NexSuccess else NexPurple, modifier = Modifier.size(16.dp))
                    Text("GPS Coordinates", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexTextPrimary)
                }
                if (!hasLocationPermission) {
                    Text("Location permission needed for GPS readout.", fontSize = 10.sp, color = NexTextSecondary)
                    Button(
                        onClick = onRequestLocationPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Text("Grant GPS Location", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    val loc = gpsLocation
                    if (loc == null) {
                        Text("Waiting for GPS/network fix...", fontSize = 10.sp, color = NexTextSecondary)
                    } else {
                        Text(
                            "Lat: ${String.format(Locale.US, "%.5f", loc.latitude)}   Lon: ${String.format(Locale.US, "%.5f", loc.longitude)}",
                            fontSize = 11.sp,
                            color = NexSuccess
                        )
                        Text(
                            "Alt: ${loc.altitude.toInt()} m • Speed: ${String.format(Locale.US, "%.1f m/s", loc.speed)}",
                            fontSize = 10.sp,
                            color = NexTextSecondary
                        )
                    }
                }
            }
        }
    }
}
