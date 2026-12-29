package dev.obsidianepoxy.parked

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Which way the phone is pointing, in degrees clockwise from north.
 *
 * The rotation vector gives a 3x3 matrix that takes device axes to world axes
 * (X = east, Y = north, Z = up), so its columns are the device axes in the world.
 *
 * - phone flat (screen up): the top of the phone (+Y) is the heading
 * - phone upright: the back of the phone (-Z) is the heading — that is the way you face
 *
 * Falls back to accelerometer + magnetometer when there is no rotation vector.
 */
class Compass(
    context: Context,
    private val onHeading: (Float) -> Unit,
    private val onAccuracy: (Boolean) -> Unit
) : SensorEventListener {

    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotation = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val mag = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val r = FloatArray(9)
    private var gravity: FloatArray? = null
    private var geo: FloatArray? = null

    /** returns false when the phone has no compass at all */
    fun start(): Boolean {
        rotation?.let {
            return sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        if (accel != null && mag != null) {
            val a = sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME)
            val m = sm.registerListener(this, mag, SensorManager.SENSOR_DELAY_GAME)
            return a && m
        }
        return false
    }

    fun stop() = sm.unregisterListener(this)

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                if (event.values.size < 3) return
                try {
                    SensorManager.getRotationMatrixFromVector(r, event.values)
                    onHeading(azimuth(r))
                } catch (e: Exception) {
                    // a bad reading is not a reason to stop
                }
            }
            Sensor.TYPE_ACCELEROMETER -> { gravity = event.values.clone(); legacy() }
            Sensor.TYPE_MAGNETIC_FIELD -> { geo = event.values.clone(); legacy() }
        }
    }

    private fun legacy() {
        val g = gravity ?: return
        val m = geo ?: return
        if (SensorManager.getRotationMatrix(r, null, g, m)) onHeading(azimuth(r))
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        onAccuracy(accuracy >= SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM)
    }

    companion object {
        /** heading in degrees clockwise from north, from a device->world rotation matrix */
        fun azimuth(r: FloatArray): Float {
            val zUp = r[8]
            val rad = if (abs(zUp) < 0.7f) {
                atan2(-r[2].toDouble(), -r[5].toDouble())   // upright: the back of the phone
            } else {
                atan2(r[1].toDouble(), r[4].toDouble())     // flat: the top of the phone
            }
            return ((Math.toDegrees(rad) + 360.0) % 360.0).toFloat()
        }
    }
}
