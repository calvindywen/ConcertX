# References

## Poster images

All bluff concert posters were found through Openverse (https://openverse.org) with the license filter set to CC0. CC0 is a public domain dedication, so no attribution is legally required. The sources are listed here for transparency. Files live in `app/src/main/assets/posters/` and were resized to 900 px wide.

| File | Title | Creator | License | Source | Openverse |
|---|---|---|---|---|---|
| hiyo.jpg | Concert Stage | Freestocks.org | CC0 1.0 | https://stocksnap.io/photo/concert-stage-5GPP7A6LVW | https://openverse.org/image/26de3db2-5daf-48df-baa3-c87c41e9fa1e |
| midnight_kopi.jpg | Rock concert in intense light (Unsplash) | Michael Mongin | CC0 1.0 | https://commons.wikimedia.org/w/index.php?curid=61692520 | https://openverse.org/image/af0eb3f4-3547-4ed6-b12e-2be4b5b33b87 |
| angkot_boys.jpg | Stadium rock concert | Michael Burridge | CC0 1.0 | https://wordpress.org/photos/photo/63461fd3bb/ | https://openverse.org/image/9a91c645-3ed7-49a8-b584-e9783741fb42 |
| sambal_sunset.jpg | Music Festival Crowd | rawpixel | CC0 1.0 | https://www.rawpixel.com/image/5969754/music-festival-crowd | https://openverse.org/image/cf23ba7c-63b0-4426-9da4-e3423e754307 |
| lagu_hujan.jpg | Rock concert in black and white (Unsplash) | Felix Russell-Saw | CC0 1.0 | https://commons.wikimedia.org/w/index.php?curid=61692686 | https://openverse.org/image/c165610d-fd42-4372-906a-6dbcd0b09868 |
| neon_ojek.jpg | Colorful stage lights background | rawpixel | CC0 1.0 | https://www.rawpixel.com/image/5906398/photo-image-background-light-public-domain | https://openverse.org/image/23ceb679-26f6-4950-8505-92ee5429b03e |
| dummy_data.jpg | Fuzzy Stage Lights | cogdogblog | CC0 1.0 | https://www.flickr.com/photos/37996646802@N01/54864897747 | https://openverse.org/image/227393aa-7fc8-462f-9463-62d77d8d61a6 |

`lany.jpg`, `niki.jpg` and `tulus.jpg` come from the project's own `asset/` folder.

## Bluff concert data

The concerts with IDs 101 to 107 in `app/src/main/assets/bluff_concerts.json` are fictional. The artists, tours and descriptions are made up. The venues are real, and their coordinates come from OpenStreetMap through Nominatim (https://nominatim.openstreetmap.org), except Null Island Arena, which is placed at 0, 0 on purpose.

| Venue | Latitude | Longitude |
|---|---|---|
| Istora Senayan, Jakarta | -6.2203380 | 106.8057496 |
| Taman Ismail Marzuki, Jakarta | -6.1891550 | 106.8398854 |
| GOR Saparua, Bandung | -6.9086470 | 107.6162166 |
| Garuda Wisnu Kencana Cultural Park, Bali | -8.8141627 | 115.1666520 |
| Jogja National Museum, Yogyakarta | -7.8000614 | 110.3532393 |
| Indonesia Convention Exhibition, BSD Tangerang | -6.3006810 | 106.6365721 |

Map data © OpenStreetMap contributors, ODbL 1.0 (https://www.openstreetmap.org/copyright).

## Tech stack

All parts are free and open source. Nothing needs an API key, account or billing.

### Language and build

| Part | What | Version |
|---|---|---|
| Language | Kotlin, built into the Android Gradle Plugin | stdlib 2.2.10 |
| Build tool | Gradle with Kotlin DSL, versions in `gradle/libs.versions.toml` | 9.4.1 |
| Android Gradle Plugin | `com.android.application` | 9.2.1 |
| Java toolchain | JDK | 21 |
| Android SDK | compileSdk 37, targetSdk 37, minSdk 37 (set to 36 temporarily for testing on an API 36 phone) | |
| UI | XML layouts with ViewBinding | |

### Libraries

| Library | Used for | Version | License |
|---|---|---|---|
| AndroidX Core KTX | Kotlin extensions such as `isVisible` and `doAfterTextChanged` | 1.19.1 | Apache 2.0 |
| AndroidX AppCompat | Base `AppCompatActivity` | 1.8.0 | Apache 2.0 |
| AndroidX Activity KTX | `enableEdgeToEdge()` and permission requests | 1.13.0 | Apache 2.0 |
| AndroidX RecyclerView | Concert, search and transaction lists with `ListAdapter` and `DiffUtil` | 1.4.0 | Apache 2.0 |
| Material Components for Android | Cards, text fields, chips, bottom navigation, dialogs, progress indicators | 1.14.0 | Apache 2.0 |
| Volley (com.android.volley:volley) | HTTP requests for the concert API and routes | 1.2.1 | Apache 2.0 |
| MapLibre Native Android (org.maplibre.gl:android-sdk) | Map, venue pin, route line and user location dot | 13.8.0 | BSD 2-Clause |
| ZXing Core (com.google.zxing:core) | Creating QR codes for tickets and QRIS, decoding QR codes at the gate | 3.5.4 | Apache 2.0 |
| AndroidX CameraX (camera-camera2, camera-lifecycle, camera-view) | Camera preview and frame analysis in the gate scanner | 1.7.0 | Apache 2.0 |

### Built into Android

| Feature | API |
|---|---|
| Database | SQLite through `SQLiteOpenHelper` (version 3), tables Users, Concerts, "Transaction" and BookedSeat |
| Login session | `SharedPreferences` |
| OTP | `SecureRandom` creates the 6-digit code, `SharedPreferences` stores it for 3 minutes, `SmsManager` sends it by SMS with a sent-status broadcast |
| OTP fallback | When there is no SIM, no SMS permission or the SMS fails (for example no credit), the code goes to a system notification through `NotificationCompat` |
| Location | `LocationManager` with the fused, GPS and network providers, without Google Play Services |
| Straight-line distance | `Location.distanceBetween` |
| Poster images | `BitmapFactory` loading from `assets/posters/` on a background thread with an `LruCache` |
| Loading animation | `ObjectAnimator` on skeleton cards, Material progress indicators |
| 3D seat view | OpenGL ES 2.0 through `GLSurfaceView` with a custom renderer, shaders and box meshes built in code |
| Custom drawn views | `Canvas` views for the venue map, seat picker, confetti, scan frame, intro stage lights, equalizer, ticket forge, printer slot and slide-to-confirm control |
| Page transitions | Theme `windowAnimationStyle`, `overrideActivityTransition`, fragment custom animations, view property animators and an animated vector icon |
| Haptics | `HapticFeedbackConstants` on seat taps, slider, printing and gate results |
| Payments | Simulated only: QRIS, Virtual Account, E-wallet and Pay at venue. No real money and no payment gateway |

### Online services

| Service | Used for | URL | Terms |
|---|---|---|---|
| OpenFreeMap | Map tiles and style (Liberty) | https://openfreemap.org | Free, no key. Attribution to OpenFreeMap and OpenStreetMap |
| OSRM on FOSSGIS servers | Car and foot routes, distance and travel time | https://routing.openstreetmap.de | Free, no key. Usage policy: https://routing.openstreetmap.de/about.html |
| Concert API (GitHub Gist) | Base concert list | see `concert_api_url` in strings.xml | Provided with the assignment |

### Tools used during development only

| Tool | Used for |
|---|---|
| Openverse API (https://openverse.org) | Finding CC0 poster images |
| Nominatim (https://nominatim.openstreetmap.org) | Looking up venue coordinates |
| Android Emulator and a physical device over ADB | Testing |
| Android Lint | Static checks |
| App icon | Drawn as an adaptive vector icon (gradient background, ticket with a music note) directly in XML |

### Not used

Room, Firebase, Supabase, Retrofit, Glide, Picasso, Coil, Google Maps, Google Play Services, Mapbox, MapTiler, Stadia Maps, osmdroid and Jetpack Compose.
