# Signal Detector App (MVP v1)

A production-quality Android application that reads and displays real-time cellular network information directly from the Android device using Android's native Telephony APIs. It works entirely on-device and does not require any external APIs or internet connection.

## Features

*   **Real-Time Data**: Displays Network Operator, Type (2G/3G/LTE/5G), Signal Strength (dBm), LTE RSRP, RSRQ, SINR, Cell ID, MCC, and MNC.
*   **5G NR Support**: Leverages newer Android APIs to display 5G NR signal information when available.
*   **Signal Quality Classification**: Automatically classifies signal quality (Excellent, Good, Fair, Weak, Very Weak, No Signal) based on industry-standard 3GPP thresholds.
*   **Auto-Refresh**: Values refresh automatically every 5 seconds.
*   **Robust Error Handling**: Gracefully handles permissions, no SIM, airplane mode, and missing data fields.
*   **Modern Architecture**: Built with Kotlin, Coroutines, Flow, MVVM, and a clean Repository pattern for easy future expansion (like GPS integration).

## Setup Instructions

1.  Clone or download this repository.
2.  Open **Android Studio** (Hedgehog or newer recommended).
3.  Select **Open** and choose the `SignalDetector` directory.
4.  Wait for Gradle to sync completely.
5.  Connect a physical Android device (Android 8.0 / API 26 or higher) with an active SIM card.
    *   *Note: Emulators generally do not simulate cellular network data properly.*
6.  Click the **Run** button (green play icon) in Android Studio to install the app on your device.

## Required Permissions

The app requires the following permissions to function correctly:

*   `READ_PHONE_STATE`: To read the operator name, network type, and general signal strength.
*   `ACCESS_FINE_LOCATION`: Strictly required by Android to read cell tower information, including Cell ID, MCC, MNC, and detailed LTE/5G metrics.
*   `ACCESS_COARSE_LOCATION`: Required alongside fine location for comprehensive cellular data access on various Android versions.

## Project Architecture

This project strictly follows the **MVVM (Model-View-ViewModel)** architectural pattern and clean architecture principles to ensure maintainability and testability.

*   **`model`**: Contains `SignalData` (an immutable data class holding the cellular snapshot) and `SignalQuality` (an enum for classification).
*   **`data`**: The `TelephonyDataSource` directly interacts with Android's `TelephonyManager`. It handles all SDK version checks, permission guards, and data extraction, returning clean `SignalData` objects.
*   **`repository`**: The `SignalRepository` defines the data fetching policy. It uses Kotlin Coroutines `Flow` to poll the data source every 5 seconds on a background thread (`Dispatchers.IO`).
*   **`ui`**:
    *   `SignalViewModel`: Bridges the repository and the View. It manages the polling lifecycle and exposes a `LiveData<SignalUiState>` (a sealed class representing Loading, Success, Error, or NoPermission states).
    *   `MainActivity`: Observes the ViewModel and updates the UI using ViewBinding. It handles permission requests and lifecycle events (stopping polling when in the background).
*   **`utils`**: Contains helper classes like `SignalQualityClassifier` (for dBm/RSRP thresholds) and `PermissionHelper`.

## Future Expansion

The architecture is designed to easily accommodate future features:

*   **GPS Tracking**: Add a `LocationDataSource` and combine its Flow with the Telephony Flow in the `SignalRepository`.
*   **Offline Maps / Heatmaps**: Save the collected `SignalData` to a local Room database via the repository.
