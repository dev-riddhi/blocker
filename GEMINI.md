# GEMINI.md

Project guidance for **Blocker** (`com.blocker.riddhiramansarkar.com`).

## Architecture & Package Structure
- `app/src/main/java/com/blocker/riddhiramansarkar/com/`
  - `model/`: `AdBlockEngine`, `AdBlockEngineWrapper`, Room `database/`, `dao/`, `entity/`, `repository/`, and `vpn/` (`LocalVpnService`, `DnsPacketParser`, `VpnController`, `VpnStateHolder`).
  - `viewmodel/`: `MainViewModel`, `StatisticsViewModel`, `FilterListViewModel`, `SettingsViewModel`.
  - `view/screens/`: `MainScreen`, `DashboardScreen`, `StatisticsScreen`, `FiltersScreen`, `SettingsScreen`.
  - `view/components/`: `ExpressiveVpnButton`, `StatCard`, `FilterListItemCard`, `ActivityLogItem`.
  - `ui/theme/`: `Color.kt`, `Theme.kt`, `Type.kt`.

## Build & Tooling Notes
- Uses **AGP 9.5.3** with built-in Kotlin (`2.2.10`) and **KSP** (`2.2.10-2.0.2`) for **Room 2.7.1** (`android.disallowKotlinSourceSets=false` in `gradle.properties`).
- Build debug APK: `.\gradlew.bat assembleDebug`

## VPN / DNS Notes
- `LocalVpnService` routes only DNS traffic (`addDnsServer("10.1.10.1")`, `addRoute("10.1.10.1", 32)`) so non-DNS internet traffic flows directly over the device's active network.
