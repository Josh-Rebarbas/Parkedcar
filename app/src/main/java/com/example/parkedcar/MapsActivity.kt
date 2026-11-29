package com.example.parkedcar

import android.Manifest
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import android.graphics.Bitmap
import android.graphics.Canvas

class MapsActivity : AppCompatActivity(), OnMapReadyCallback {

    private var map: GoogleMap? = null
    private var carMarker: Marker? = null
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var sharedPreferences: SharedPreferences

    // Step 5: request permission
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                enableMyLocation()
                moveCarToCurrentLocation()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_maps)

        sharedPreferences = getPreferences(MODE_PRIVATE)
        fusedClient = LocationServices.getFusedLocationProviderClient(this)

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        // Step 3: "I'm parked here" button
        findViewById<Button>(R.id.parkedButton).setOnClickListener {
            requestLocationAndPark()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        map?.uiSettings?.isZoomControlsEnabled = true

        if (hasLocationPermission()) enableMyLocation()

        // Step 10 (bonus): restore saved location
        val saved = restoreLocation()
        if (saved != null) {
            placeCarMarker(saved)
            map?.moveCamera(CameraUpdateFactory.newLatLngZoom(saved, 17f))
        } else if (hasLocationPermission()) {
            // Show the user's current location on the map at first launch
            getCurrentLocation { latLng ->
                map?.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
            }
        }
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    private fun enableMyLocation() {
        if (hasLocationPermission()) {
            map?.isMyLocationEnabled = true // blue dot = current location
        }
    }

    // Step 5: ask for permission, show rationale dialog if needed
    private fun requestLocationAndPark() {
        when {
            hasLocationPermission() -> moveCarToCurrentLocation()
            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                AlertDialog.Builder(this)
                    .setTitle("Location permission needed")
                    .setMessage("We need your location to remember where you parked your car.")
                    .setPositiveButton("OK") { _, _ ->
                        permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            else -> permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    // Step 6 + 8: get current location and move the car icon there
    private fun moveCarToCurrentLocation() {
        getCurrentLocation { latLng ->
            placeCarMarker(latLng)
            map?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 17f))
            saveLocation(latLng) // Step 9 (bonus)
        }
    }

    @Suppress("MissingPermission")
    private fun getCurrentLocation(onResult: (LatLng) -> Unit) {
        if (!hasLocationPermission()) return
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { location ->
                location?.let { onResult(LatLng(it.latitude, it.longitude)) }
            }
    }

    // Step 7: car icon on the map
    private fun placeCarMarker(latLng: LatLng) {
        if (carMarker == null) {
            carMarker = map?.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title("Your car is parked here")
                    .icon(bitmapFromVector(R.drawable.ic_car))
            )
        } else {
            carMarker?.position = latLng
        }
    }

    private fun bitmapFromVector(resId: Int): BitmapDescriptor {
        val drawable = ResourcesCompat.getDrawable(resources, resId, null)!!
        val bitmap = Bitmap.createBitmap(
            drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }

    // Step 9 (bonus): save to SharedPreferences
    private fun saveLocation(latLng: LatLng) {
        getPreferences(MODE_PRIVATE)?.edit()?.apply {
            putString("latitude", latLng.latitude.toString())
            putString("longitude", latLng.longitude.toString())
            apply()
        }
    }

    // Step 10 (bonus): restore from SharedPreferences
    private fun restoreLocation(): LatLng? {
        val latitude = sharedPreferences.getString("latitude", null)?.toDoubleOrNull() ?: return null
        val longitude = sharedPreferences.getString("longitude", null)?.toDoubleOrNull() ?: return null
        return LatLng(latitude, longitude)
    }
}
