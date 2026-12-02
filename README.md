# TerraStamp — GPS Geotag Camera & Photo Log

TerraStamp is an ad-free, fast Android camera and photo-log application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, and **CameraX**. It captures high-resolution photos with a live real-time GPS overlay card (address, coordinates, altitude, accuracy, compass heading, radar pin, and optional group tags) and embeds full GPS & address EXIF metadata into every JPEG.

---

## Download & Install on Mobile (GitHub APK)

Every push to `main` (or tagged release `v*`) automatically builds an installable Android APK via **GitHub Actions**:

### Option 1: Direct Download from GitHub Releases (Recommended on Phone)
> Note: Enable **Settings → Actions → General → Workflow permissions → Read and write permissions** in your GitHub repository so the workflow can automatically publish Releases.

1. Open this repository on your Android phone and tap **Releases** (or go to `/releases`).
2. Under **TerraStamp Latest Build** (or the latest version tag), tap **`TerraStamp-latest.apk`** to download.
3. Open the downloaded `.apk` file and confirm **Install** (enable *Install unknown apps* for your browser if prompted).

### Option 2: Download from GitHub Actions Artifacts (Works Even Without Release Permissions)
1. Open the **Actions** tab in this repository.
2. Select the latest **Build Android APK** workflow run.
3. Under **Artifacts**, download **`TerraStamp-APK`**, extract the zip on your phone, and install **`TerraStamp-latest.apk`**.

> Tip: You can also track this repository URL in **Obtainium** to receive automatic one-tap mobile updates whenever a new Release is published.

---

## Key Features

- **Real-Time GPS Camera Overlay**: Displays live street address, city/country, exact latitude & longitude, altitude, GPS accuracy (`±m`), live compass azimuth, timestamp, radar mini-map, and optional `# Group / Project` tags directly on the viewfinder.
- **One-Tap Stamp Toggle**: Switch **Stamp ON / OFF** at any time on the viewfinder—clean photos still preserve embedded GPS EXIF metadata.
- **Full EXIF Metadata Embedding**: Writes `GPSLatitude`, `GPSLongitude`, `GPSAltitude`, UTC timestamps, and structured JSON location/group details into every JPEG file, and exports copies to `Pictures/TerraStamp`.
- **Responsive Photo Log Gallery**: Adaptive phone & tablet grid (with split-pane detail preview on wide screens), location search, city/tag/stamp filter chips, and sorting by **Newest**, **Oldest**, **Nearest to Me** (live Haversine distance), or **Location A–Z**.
- **Full-Screen Viewer & Inspector**: Pinch-to-zoom, swipeable photo pager, live EXIF tag reader, 1-tap coordinate copy, **Open in Maps**, **Share**, and **Delete**.

---

## Building Locally

Requirements: **JDK 17**, **Android SDK (API 36)**, and **Gradle 9.3.1**.

```bash
# Restore debug keystore (if not present)
base64 -d debug.keystore.base64 > debug.keystore

# Build debug APK
gradle assembleDebug
```

The output APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
