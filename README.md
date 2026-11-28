# Ninimum native apps (Kotlin)

Native replacements for the .NET MAUI apps, one Gradle project:

| Module | What | Status |
|---|---|---|
| `shared/` | Kotlin Multiplatform core: server calls (Ktor), models, sign-in rules, phone format. Used by every app; iOS later. | started |
| `customer/` | Customer Android app, `com.ninimum.app` (Jetpack Compose). Installs over the MAUI app (same id, same signing key). | step 1a |
| `courier/`, `warehouse/` | Later. | — |

Server: `https://ninimum.uz/ninimum/api/v1/` (same API as the MAUI apps; nothing changes on the server).

## Build (Debug, Android)
```
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
./gradlew :customer:assembleDebug        # → customer/build/outputs/apk/debug/customer-debug.apk
```
`local.properties` (not in git) holds `sdk.dir`. iOS targets are added in `shared/build.gradle.kts` when the iOS app starts (needs Xcode).

Texts: `customer/src/main/res/values*/strings.xml` were generated from the MAUI `AppResource*.resx` (uz default, ru, en).
