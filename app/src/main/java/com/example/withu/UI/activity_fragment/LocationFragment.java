package com.example.withu.UI.activity_fragment;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.withu.R;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.List;
import java.util.Locale;

public class LocationFragment extends Fragment {

    private TextView tvGpsBadge, tvDetectedAddress, tvCoordinates;
    private FusedLocationProviderClient fusedLocationClient;

    private Double currentLat = null;
    private Double currentLng = null;
    private String resolvedAddress = "";

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                if (Boolean.TRUE.equals(fineGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    fetchCurrentLocation();
                } else {
                    tvGpsBadge.setText(R.string.status_gps_unavailable);
                    Toast.makeText(getContext(), R.string.err_location_permission, Toast.LENGTH_LONG).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_location, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        tvGpsBadge = view.findViewById(R.id.tvGpsBadge);
        tvDetectedAddress = view.findViewById(R.id.tvDetectedAddress);
        tvCoordinates = view.findViewById(R.id.tvCoordinates);

        view.findViewById(R.id.btnRefreshLocation).setOnClickListener(v -> checkPermissionAndFetch());
        view.findViewById(R.id.btnOpenInMaps).setOnClickListener(v -> openInGoogleMaps());
        view.findViewById(R.id.btnShareLocation).setOnClickListener(v -> shareLiveLocation());

        checkPermissionAndFetch();
    }

    private void checkPermissionAndFetch() {
        boolean hasFine = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (hasFine || hasCoarse) {
            fetchCurrentLocation();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void fetchCurrentLocation() {
        tvGpsBadge.setText(R.string.status_fetching_gps);
        CancellationTokenSource cts = new CancellationTokenSource();

        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                .addOnSuccessListener(location -> {
                    if (!isAdded()) return;
                    if (location != null) {
                        updateLocationUi(location);
                    } else {
                        fusedLocationClient.getLastLocation().addOnSuccessListener(lastLoc -> {
                            if (!isAdded()) return;
                            if (lastLoc != null) {
                                updateLocationUi(lastLoc);
                            } else {
                                tvGpsBadge.setText(R.string.status_gps_unavailable);
                            }
                        });
                    }
                })
                .addOnFailureListener(e -> {
                    if (isAdded()) {
                        tvGpsBadge.setText(R.string.status_gps_unavailable);
                    }
                });
    }

    private void updateLocationUi(Location location) {
        currentLat = location.getLatitude();
        currentLng = location.getLongitude();

        tvGpsBadge.setText(R.string.status_gps_active);
        tvCoordinates.setText(String.format(Locale.US, "%.6f, %.6f", currentLat, currentLng));

        new Thread(() -> {
            String addressText = getString(R.string.address_unavailable);
            try {
                Geocoder geocoder = new Geocoder(requireContext(), Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(currentLat, currentLng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    addressText = addresses.get(0).getAddressLine(0);
                }
            } catch (Exception ignored) {
            }

            final String finalAddress = addressText;
            if (isAdded() && getActivity() != null) {
                getActivity().runOnUiThread(() -> {
                    resolvedAddress = finalAddress;
                    tvDetectedAddress.setText(finalAddress);
                });
            }
        }).start();
    }

    private void openInGoogleMaps() {
        if (currentLat == null || currentLng == null) {
            Toast.makeText(getContext(), R.string.err_location_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }
        String uri = String.format(Locale.US, "geo:%f,%f?q=%f,%f(My+Location)",
                currentLat, currentLng, currentLat, currentLng);
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
        startActivity(mapIntent);
    }

    private void shareLiveLocation() {
        if (currentLat == null || currentLng == null) {
            Toast.makeText(getContext(), R.string.err_location_not_ready, Toast.LENGTH_SHORT).show();
            return;
        }
        String latStr = String.format(Locale.US, "%.6f", currentLat);
        String lngStr = String.format(Locale.US, "%.6f", currentLng);
        String shareText = getString(R.string.share_location_template, resolvedAddress, latStr, lngStr);

        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
        startActivity(Intent.createChooser(sendIntent, getString(R.string.btn_share_location)));
    }
}