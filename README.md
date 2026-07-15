# SkyCast 🌤️

SkyCast is a high-fidelity, premium Android Weather application developed using **Kotlin**, **Jetpack Compose**, and modern Android architectural practices. Inspired by the sleek minimalist designs of iOS Weather and Google Weather, SkyCast dynamically alters its backgrounds and visual elements to match current environmental conditions in real time, delivering a beautiful and intuitive user experience.

---

## ✨ Features

- **📍 Dynamic GPS Integration**: Automatically requests location permissions and contacts Google Play Services Location APIs to acquire the user's coordinates.
- **🗺️ Smart Reverse Geocoding**: Utilizes the standard Android SDK `Geocoder` system to convert geographic coordinates (Latitude & Longitude) directly into fully resolved names (City, State, Country) completely offline and free.
- **⚡ Real-Time Weather Metrics**: Offers extensive meteorological statistics, including:
  - Current Temperature & Feels Like temperature
  - Daily minimum and maximum temperatures
  - WMO-standard Weather Conditions
  - Humidity, Wind Speed, UV Index, and Barometric Pressure
  - Air Quality Indices (US AQI PM2.5, PM10)
- **📊 Detailed Forecast Timelines**:
  - **Hourly (24 Hours)**: Interactive horizontal scrolling cards displaying temperature, weather condition codes, and hourly precipitation probabilities.
  - **7-Day Daily Forecast**: Clean daily forecast timeline showing day names, weather emojis, UV indicators, and precise temperature margins.
- **🎨 Premium Adaptive Interface**:
  - **Dynamic Atmosphere**: The entire screen background shifts seamlessly through high-contrast gradients matching current weather (Sunny Day, Clear Night, Overcast, Rain, Snow, Thunderstorm, Fog).
  - **Glassmorphic Cards**: Glass-textured widgets utilizing translucent Material 3 compositions (`Color.White.copy(alpha = 0.08f)`) paired with thin high-density outlines and drop shadows to establish visual depth.
  - **Smooth Micro-Interactions**: Floating and scaling weather emojis powered by infinite spring transitions.
- **🗄️ Offline Caching & Favorites**:
  - **SQLite Room DB**: Persists the complete weather response, serialized JSON forecasts, and metadata locally. When launching offline, cached results are displayed immediately.
  - **Curated Favorites**: Search, add, and remove favorite cities, synchronized through local streams.
- **⚙️ Interactive Settings Panel**: Real-time switch to toggle between **Celsius (°C)** and **Fahrenheit (°F)** metrics dynamically across all components.
- **🛡️ Robust Error Grids**: Informative error screens with actionable retries for situations involving no network connection or disabled location services.

---

## 🏗️ Architecture

SkyCast strictly follows **Clean Architecture** principles and the **MVVM (Model-View-ViewModel)** design pattern with a reactive repository pattern:

```
com.example
│
├── data
│   ├── api          # RetrofitClient & WeatherApiService endpoints
│   ├── model        # Open-Meteo current, daily, and geocoding JSON data transfer models
│   ├── local        # Room Database, WeatherEntity Cache, and FavoriteCityEntity DAOs
│   └── repository   # WeatherRepository single-source-of-truth coordinator
│
├── ui
│   ├── theme        # Color palettes, custom typography, and Material 3 definitions
│   └── WeatherViewModel.kt  # Unified state container & business logic controller
│
└── MainActivity.kt  # Compose Entry Point (Layout grids, overlays, permissions launcher)
```

- **Dependency Injection**: Outfitted with standard **Constructor Injection** and a Service Locator via `SkyCastApplication` to avoid compile conflicts, maintain lightweight build speeds, and ensure 100% type safety on Kotlin 2.2.10.
- **Flow & Coroutines**: Reactive stream updates utilizing Kotlin Coroutines, Room DAOs returning `Flow<List<FavoriteCityEntity>>`, and ViewModel states managed via `StateFlow` to guarantee leak-free thread containment.

---

## 🚀 Setup & API Instructions

SkyCast works **completely out of the box with zero manual API key setup**! It is engineered to query the free, rate-limit-friendly, highly reliable **Open-Meteo REST & Geocoding APIs**, resolving the need to provision personal development keys:

1. **Forecast Feeds**: `https://api.open-meteo.com/v1/forecast`
2. **Geocoding City Search**: `https://geocoding-api.open-meteo.com/v1/search`
3. **Air Quality Index**: `https://air-quality-api.open-meteo.com/v1/air-quality`

### Running the App:

1. Import the project root directory into **Android Studio**.
2. Sync the project with the Gradle files.
3. Deploy the application to an Android device or emulator running **API Level 24+**.
4. When prompted, grant Location Permissions to enable real-time GPS synchronization. If denied, the app automatically fails over to London or custom-searched cities gracefully.

---

## 🧪 Testing

The codebase includes standard local JVM and visual regression checks:

- **Local Unit Tests**: Executed via **Robolectric** to check context bindings, resource files, and string declarations. Run:
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Screenshot Verification**: Executed via **Roborazzi** to confirm pixel-perfect visual state layout consistency. Run:
  ```bash
  gradle :app:verifyRoborazziDebug
  ```
