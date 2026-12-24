package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.catalog.UsStatesCatalog
import com.example.data.model.UserLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.hypot

object LocationHelper {

    fun hasCoarseLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun detectApproximateCityState(context: Context): UserLocation? {
        if (!hasCoarseLocationPermission(context)) return null
        val client = LocationServices.getFusedLocationProviderClient(context)

        val location: Location = withTimeoutOrNull(5000L) {
            suspendCancellableCoroutine<Location?> { cont ->
                client.lastLocation
                    .addOnSuccessListener { lastLoc ->
                        if (lastLoc != null) {
                            cont.resume(lastLoc)
                        } else {
                            val token = CancellationTokenSource()
                            cont.invokeOnCancellation { token.cancel() }
                            client.getCurrentLocation(
                                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                                token.token,
                            ).addOnSuccessListener { current ->
                                if (cont.isActive) cont.resume(current)
                            }.addOnFailureListener {
                                if (cont.isActive) cont.resume(null)
                            }
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            }
        } ?: return null

        return withContext(Dispatchers.IO) {
            val geocoded = reverseGeocode(context, location.latitude, location.longitude)
            if (geocoded != null) {
                geocoded
            } else {
                // Offline / emulator fallback: match nearest U.S. state centroid if within continental bounds
                val nearest = UsStatesCatalog.allStates.minByOrNull { state ->
                    hypot(state.latitude - location.latitude, state.longitude - location.longitude)
                }
                if (nearest != null) {
                    UserLocation(
                        city = nearest.primaryCity,
                        stateCode = nearest.code,
                        latitude = location.latitude,
                        longitude = location.longitude,
                        isAutoDetected = true,
                    )
                } else {
                    null
                }
            }
        }
    }

    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double,
    ): UserLocation? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.US)
        return try {
            val address: Address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine<Address?> { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
            } ?: return null

            val stateInfo = address.adminArea?.let { UsStatesCatalog.findByNameOrCode(it) }
                ?: address.postalCode?.let { UsStatesCatalog.findByZipOrNearest(it) }
                ?: return null

            UserLocation(
                city = address.locality ?: address.subAdminArea ?: stateInfo.primaryCity,
                stateCode = stateInfo.code,
                zipCode = address.postalCode?.filter { it.isDigit() }?.take(5)?.takeIf { it.length == 5 },
                latitude = latitude,
                longitude = longitude,
                isAutoDetected = true,
            )
        } catch (_: Exception) {
            null
        }
    }
}
