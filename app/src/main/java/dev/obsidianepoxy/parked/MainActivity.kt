package dev.obsidianepoxy.parked

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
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
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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

/** one position reading, with what we know about how good it is */
private data class Fix(val lat: Double, val lon: Double, val accuracy: Float, val at: Long, val gps: Boolean)

private fun granted(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

private fun fixOf(location: Location): Fix = Fix(
    lat = location.latitude,
    lon = location.longitude,
    accuracy = if (location.hasAccuracy()) location.accuracy else 999f,
    at = location.time,
    gps = location.provider == LocationManager.GPS_PROVIDER
)

/**
 * Keep the reading that is actually better: a GPS fix beats a network one, a newer
 * fix beats an old one, and a much noisier fix is ignored.
 */
private fun better(prev: Fix?, next: Fix): Boolean {
    if (prev == null) return true
    val age = next.at - prev.at
    if (age > 20_000) return true
    if (next.gps && !prev.gps) return true
    if (!next.gps && prev.gps) return false
    return next.accuracy <= prev.accuracy + 8f
}

@Composable
fun ParkedScreen() {
    val context = LocalContext.current
    val store = remember { ParkedStore(context) }

    var spot by remember { mutableStateOf(store.load()) }
    var here by remember { mutableStateOf<Fix?>(null) }
    var heading by remember { mutableStateOf(0f) }
    var compassOk by remember { mutableStateOf(true) }
    var compassCalibrated by remember { mutableStateOf(true) }
    var hasPermission by remember { mutableStateOf(granted(context)) }
    var calibrating by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }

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
                val fix = fixOf(location)
                if (better(here, fix)) here = fix
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        var started = false
        if (hasPermission) {
            try {
                // GPS first; the network provider only fills in while GPS has no fix (indoors)
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener)
                    started = true
                }
                if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 0f, listener)
                    started = true
                }
                // a recent last-known fix, so the screen is not empty while GPS warms up
                lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)?.let { loc ->
                    if (System.currentTimeMillis() - loc.time < 120_000) {
                        val fix = fixOf(loc)
                        if (better(here, fix)) here = fix
                    }
                }
            } catch (e: SecurityException) {
                // permission was taken away between the check and here
            } catch (e: Exception) {
                // a provider that refuses is not a reason to crash
            }
        }
        onDispose { if (started) lm.removeUpdates(listener) }
    }

    // which way is the phone pointing
    DisposableEffect(Unit) {
        val compass = Compass(
            context,
            onHeading = { heading = it },
            onAccuracy = { ok -> compassCalibrated = ok }
        )
        compassOk = compass.start()
        onDispose { compass.stop() }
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
                calibrating -> {
                    Text(
                        "CALIBRATE THE COMPASS",
                        color = ACCENT,
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Hold the phone in front of you and trace a figure 8 in the air — three times, slowly. Keep it away from metal and magnets.",
                        color = DIM,
                        textAlign = TextAlign.Center,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        if (compassCalibrated) "the compass is accurate now" else "still calibrating…",
                        color = if (compassCalibrated) ACCENT else DIM,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = { calibrating = false },
                        colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = BG),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("done") }
                }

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
                            val fix = here
                            if (fix != null) {
                                store.save(fix.lat, fix.lon)
                                spot = store.load()
                                note = ""
                            } else {
                                note = "no location yet — step outside and give it a moment"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ACCENT, contentColor = BG),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                    ) {
                        Text("I parked here", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when {
                            note.isNotEmpty() -> note
                            now == null -> "finding you…"
                            else -> "±${now.accuracy.roundToInt()} m · " + (if (now.gps) "GPS" else "network")
                        },
                        color = DIM,
                        fontSize = 13.sp
                    )
                }

                else -> {
                    val dist = if (now != null)
                        Geo.distance(now.lat, now.lon, parked.lat, parked.lon) else null
                    val toCar = if (now != null)
                        Geo.bearing(now.lat, now.lon, parked.lat, parked.lon) else 0.0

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
                        buildString {
                            append("parked at ")
                            append(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(parked.at)))
                            if (now != null) append("  ·  ±${now.accuracy.roundToInt()} m")
                        },
                        color = DIM,
                        fontSize = 14.sp
                    )

                    if (!compassOk) {
                        Spacer(Modifier.height(6.dp))
                        Text("no compass on this phone — the arrow will not turn", color = DIM, fontSize = 12.sp)
                    } else {
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { calibrating = true }) {
                            Text(
                                if (compassCalibrated) "calibrate compass" else "compass needs calibrating",
                                color = ACCENT,
                                fontSize = 13.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val fix = here
                            if (fix != null) {
                                store.save(fix.lat, fix.lon)
                                spot = store.load()
                            } else {
                                note = "no location yet — step outside and give it a moment"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CARD, contentColor = INK),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("parked somewhere else") }

                    TextButton(onClick = {
                        store.clear()
                        spot = null
                        note = ""
                    }) { Text("I'm driving away — clear", color = DIM) }
                }
            }

            Spacer(Modifier.height(22.dp))
            Text("works offline · nothing leaves this phone", color = Color(0xFF4A5668), fontSize = 11.sp)
        }
    }
}
