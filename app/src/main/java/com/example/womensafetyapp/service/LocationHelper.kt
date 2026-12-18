package com.example.womensafetyapp.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val addressSummary: String,
    val mapsUrl: String
)

class LocationHelper(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): Result<LocationSnapshot> {
        if (!hasLocationPermission()) {
            return Result.failure(SecurityException("Location permission not granted"))
        }

        val location = withTimeoutOrNull(8_000L) {
            fetchFromFusedClient()
        } ?: fetchFromLocationManager()

        if (location == null) {
            return Result.failure(
                IllegalStateException("Unable to acquire GPS fix. Make sure device Location is enabled.")
            )
        }

        val address = reverseGeocode(location.latitude, location.longitude)
        val mapsUrl = buildGoogleMapsUrl(location.latitude, location.longitude)
        return Result.success(
            LocationSnapshot(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracy,
                addressSummary = address,
                mapsUrl = mapsUrl
            )
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun fetchFromFusedClient(): Location? =
        suspendCancellableCoroutine { cont ->
            try {
                val client = LocationServices.getFusedLocationProviderClient(context)
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }

                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            if (cont.isActive) cont.resume(loc)
                        } else {
                            client.lastLocation
                                .addOnSuccessListener { last ->
                                    if (cont.isActive) cont.resume(last)
                                }
                                .addOnFailureListener {
                                    if (cont.isActive) cont.resume(null)
                                }
                        }
                    }
                    .addOnFailureListener {
                        client.lastLocation
                            .addOnSuccessListener { last ->
                                if (cont.isActive) cont.resume(last)
                            }
                            .addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                    }
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }

    @SuppressLint("MissingPermission")
    private fun fetchFromLocationManager(): Location? {
        return try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return null
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            providers
                .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
                .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
                .maxByOrNull { it.time }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun reverseGeocode(latitude: Double, longitude: Double): String =
        withContext(Dispatchers.IO) {
            val fallback = String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
            if (!Geocoder.isPresent()) return@withContext fallback

            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    withTimeoutOrNull(3_000L) {
                        suspendCancellableCoroutine { cont ->
                            geocoder.getFromLocation(
                                latitude,
                                longitude,
                                1,
                                object : Geocoder.GeocodeListener {
                                    override fun onGeocode(addresses: MutableList<Address>) {
                                        if (cont.isActive) {
                                            cont.resume(formatAddress(addresses.firstOrNull()) ?: fallback)
                                        }
                                    }

                                    override fun onError(errorMessage: String?) {
                                        if (cont.isActive) cont.resume(fallback)
                                    }
                                }
                            )
                        }
                    } ?: fallback
                } else {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                    formatAddress(addresses?.firstOrNull()) ?: fallback
                }
            } catch (_: Exception) {
                fallback
            }
        }

    private fun formatAddress(address: Address?): String? {
        if (address == null) return null
        val parts = listOfNotNull(
            address.thoroughfare ?: address.featureName,
            address.subLocality ?: address.locality,
            address.adminArea
        ).distinct().filter { it.isNotBlank() }
        return if (parts.isNotEmpty()) parts.joinToString(", ") else address.getAddressLine(0)
    }

    companion object {
        fun buildGoogleMapsUrl(latitude: Double, longitude: Double): String =
            String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)
    }
}
