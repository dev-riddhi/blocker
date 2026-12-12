# Blocker

A local DNS-based ad and tracker blocker for Android built with Jetpack Compose, Material 3 Expressive, Room, and Android `VpnService`.

## Features
- **Local VPN DNS Filtering**: Intercepts DNS queries locally via `LocalVpnService` (`10.1.10.1/32`) and forwards allowed queries to the configured upstream DNS (default `1.1.1.1`) over a protected socket.
- **Filter Lists & Custom Rules**: Manage built-in filter subscriptions and add custom blocking rules stored in Room.
- **Analytics & Activity Log**: Track blocked requests, today/all-time counts, top blocked domains, and recent activity.
- **Material 3 Expressive UI**: Custom dark and light themes with support for system/light/dark mode and custom upstream DNS settings.

## Tech Stack
- **Language**: Kotlin 2.2.10
- **UI**: Jetpack Compose + Material 3
- **Database**: Room 2.7.1 (with KSP)
- **Build**: Android Gradle Plugin (AGP) 9.5.3

## Building
```bash
./gradlew assembleDebug
```
On Windows PowerShell:
```powershell
.\gradlew.bat assembleDebug
```

## License
This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.
