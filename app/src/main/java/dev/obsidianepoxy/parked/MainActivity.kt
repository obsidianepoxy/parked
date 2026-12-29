package dev.obsidianepoxy.parked

import android.Manifest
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
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import kotlin.math.roundToInt
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ParkedScreen() }
    }
}

private val BG = Color(0xFF0E1116)
private val CARD = Color(0xFF171C25)
private val INK = Color(0xFFE8EEF7)
private val DIM = Color(0xFF8A97AB)
private val ACCENT = Color(0xFF7FE3FF)

private fun granted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

@Composable
fun ParkedScreen() {
    val context = LocalContext.current
    val store = remember { ParkedStore(context) }

    var spot by remember { mutableStateOf(store.load()) }
    var here by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var heading by remember { mutableStateOf(0f) }
    var hasPermission by remember { mutableStateOf(granted(context)) }

    val ask = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermission = result.values.any { it } || granted(context)
    }

    // ask once, after the first frame — never during composition
    LaunchedEffect(Unit) {
        if (!granted(context)) {
            ask.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // where am I
    DisposableEffect(hasPermission) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                here = location.latitude to location.longitude
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        var started = false
        if (hasPermission) {
            try {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, listener)
                    started = true
                }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000L, 1f, listener)
                    started = true
                }
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let {
                    here = it.latitude to it.longitude
                }
            } catch (e: SecurityException) {
                // permission was taken away between the check and here
            } catch (e: Exception) {
                // a provider that refuses is not a reason to crash
            }
        }
        onDispose { if (started) lm.removeUpdates(listener) }
    }

    // which way is north
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotation = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                try {
                    val r = FloatArray(9)
                    val o = FloatArray(3)
                    SensorManager.getRotationMatrixFromVector(r, event.values)
                    SensorManager.getOrientation(r, o)
                    heading = ((Math.toDegrees(o[0].toDouble()) + 360.0) % 360.0).toFloat()
                } catch (e: Exception) {
                    // a bad sensor reading should never take the screen down
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (rotation != null) sm.registerListener(listener, rotation, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm.unregisterListener(listener) }
    }

    val now = here
    val parked = spot

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BG)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("PARKED", color = ACCENT, fontSize = 13.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))

            when {
                !hasPermission -> {
                    Text(
                        "Parked needs your location to remember where you left the car. Nothing leaves the phone.",
                        color = DIM,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            ask.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = BG),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("allow location") }
                }

                parked == null -> {
                    Text(
                        "Walk away from the car and tap this. That is the whole app.",
                        color = DIM,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = {
                            now?.let {
                                store.save(it.first, it.second)
                                spot = store.load()
                            }
                        },
                        enabled = now != null,
                        colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = BG),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(56.dp)
                    ) {
                        Text(if (now == null) "waiting for a fix…" else "I parked here", fontSize = 16.sp)
                    }
                }

                else -> {
                    val dist = if (now != null)
                        Geo.distance(now.first, now.second, parked.lat, parked.lon) else null
                    val toCar = if (now != null)
                        Geo.bearing(now.first, now.second, parked.lat, parked.lon) else 0.0

                    Box(
                        modifier = Modifier
                            .size(210.dp)
                            .background(CARD, RoundedCornerShape(105.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "↑",
                            color = ACCENT,
                            fontSize = 96.sp,
                            modifier = Modifier.rotate((toCar - heading).toFloat())
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = when {
                            dist == null -> "finding you…"
                            dist < 10 -> "you're right here"
                            dist < 1000 -> "${dist.roundToInt()} m"
                            else -> String.format(Locale.US, "%.1f km", dist / 1000.0)
                        },
                        color = INK,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Light
                    )

                    Spacer(Modifier.height(6.dp))
                    Text(
                        "parked at " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(parked.at)),
                        color = DIM,
                        fontSize = 14.sp
                    )

                    Spacer(Modifier.height(26.dp))

                    Button(
                        onClick = {
                            now?.let {
                                store.save(it.first, it.second)
                                spot = store.load()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CARD, contentColor = INK),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("parked somewhere else") }

                    TextButton(onClick = {
                        store.clear()
                        spot = null
                    }) { Text("I'm driving away — clear", color = DIM) }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text("works offline · nothing leaves this phone", color = Color(0xFF4A5668), fontSize = 11.sp)
        }
    }
}
