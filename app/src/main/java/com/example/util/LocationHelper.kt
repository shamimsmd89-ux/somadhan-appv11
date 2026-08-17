package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class LocationResult(
    val latitude: Double,
    val longitude: Double,
    val address: String
)

sealed class LocationFetchResult {
    data class Success(val location: LocationResult) : LocationFetchResult()
    object PermissionDenied : LocationFetchResult()
    data class Error(val message: String) : LocationFetchResult()
}

object LocationHelper {

    val BD_DEFAULT_LOCATIONS = listOf(
        LocationResult(23.8069, 90.3687, "মিরপুর-১০, ঢাকা"),
        LocationResult(23.7461, 90.3742, "ধানমন্ডি-২৭, ঢাকা"),
        LocationResult(23.8759, 90.3795, "উত্তরা সেক্টর-৩, ঢাকা"),
        LocationResult(23.7925, 90.4078, "বনানী, ঢাকা"),
        LocationResult(23.7916, 90.4167, "গুলশান-২, ঢাকা"),
        LocationResult(23.7570, 90.3904, "ফার্মগেট, ঢাকা"),
        LocationResult(23.7772, 90.4055, "মহাখালী, ঢাকা"),
        LocationResult(22.3384, 91.8317, "আগ্রাবাদ, চট্টগ্রাম"),
        LocationResult(24.8949, 91.8687, "জিন্দাবাজার, সিলেট"),
        LocationResult(24.3636, 88.6241, "সাহেব বাজার, রাজশাহী"),
        LocationResult(22.8456, 89.5403, "শিববাড়ি মোড়, খুলনা")
    )

    fun hasLocationPermission(context: Context): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    suspend fun getCurrentLocation(context: Context): LocationFetchResult {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        // If permission is not granted, return PermissionDenied - never silently return default location!
        if (!hasFine && !hasCoarse) {
            return LocationFetchResult.PermissionDenied
        }

        val isGmsAvailable = try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        } catch (_: Throwable) {
            false
        }

        if (isGmsAvailable) {
            try {
                val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
                val location: Location? = fusedLocationClient.lastLocation.await()
                if (location != null) {
                    val address = getAddressFromCoordinates(context, location.latitude, location.longitude)
                    return LocationFetchResult.Success(LocationResult(location.latitude, location.longitude, address))
                }
            } catch (_: Throwable) {
                // Fallback to LocationManager if Google Play Services fails
            }
        }

        try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val lastGps = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val lastNetwork = locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            val bestLocation = lastGps ?: lastNetwork
            if (bestLocation != null) {
                val address = getAddressFromCoordinates(context, bestLocation.latitude, bestLocation.longitude)
                return LocationFetchResult.Success(LocationResult(bestLocation.latitude, bestLocation.longitude, address))
            }
        } catch (_: Throwable) {
            // Ignored
        }

        // Return default Dhaka location ONLY when permission is granted but hardware/network GPS fix unavailable
        return LocationFetchResult.Success(BD_DEFAULT_LOCATIONS.first())
    }

    private fun getAddressFromCoordinates(context: Context, latitude: Double, longitude: Double): String {
        try {
            val geocoder = Geocoder(context, Locale.Builder().setLanguage("bn").setRegion("BD").build())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                val subLoc = addr.subLocality ?: addr.locality ?: addr.subAdminArea ?: addr.adminArea
                val city = addr.locality ?: addr.adminArea ?: "বাংলাদেশ"
                if (!subLoc.isNullOrBlank()) {
                    return "$subLoc, $city"
                }
            }
        } catch (_: Throwable) {
            // Geocoder failure fallback
        }

        // Match closest preset
        var closest = BD_DEFAULT_LOCATIONS.first()
        var minDist = Double.MAX_VALUE
        for (loc in BD_DEFAULT_LOCATIONS) {
            val d = DistanceUtil.calculateDistanceKm(latitude, longitude, loc.latitude, loc.longitude)
            if (d < minDist) {
                minDist = d
                closest = loc
            }
        }
        return closest.address
    }
}
