# Same-Wi-Fi browser upload integration

New implementation files:

- `app/src/main/java/com/wavepocket/radio/WifiMusicUpload.kt`
- `app/src/test/java/com/wavepocket/radio/WifiMusicUploadTest.kt`

No existing app, manifest, Gradle, storage, or README file is changed. The current manifest already includes `INTERNET` and permits cleartext HTTP, which is needed for a same-LAN browser connection. The server locates an IPv4 address on an active `wlan*`/`wifi*` interface and binds its listening socket directly to that address (not `0.0.0.0`); if none is available, starting fails with a user-facing explanation. VPN-only, Ethernet-only, cellular-only, some vendor-named Wi-Fi interfaces, and devices that isolate Wi-Fi clients may not work. This implementation does not attempt to bypass those limits or assume internet connectivity.

## Host wiring

Present `WifiMusicUploadSheet` when the user chooses an explicit “Upload from computer” action:

```kotlin
if (showWifiUpload) {
    WifiMusicUploadSheet(
        onDismiss = { showWifiUpload = false },
        onUploaded = { savedFile ->
            // Add/import this app-private file into AppData using the host's existing flow.
        }
    )
}
```

The callback is invoked on the main thread once a complete upload is written to the app-private external Music directory (`getExternalFilesDir(Environment.DIRECTORY_MUSIC)`; internal `filesDir/Music` is fallback). Host integration should use the existing AppStorage/AppData add/import mechanism; this standalone change deliberately does not guess the host's persistence model. A saved file may be deleted if the host later chooses not to import it.

The sheet owns the server lifecycle: closing the sheet or tapping **Stop server** closes the listening socket and invalidates the session. Start is explicit and the server is never started in the background. A fresh server instance creates a new 192-bit SecureRandom session token. The displayed URL embeds that token; treat the URL as a credential and share only with a trusted computer.

## Protocol / constraints

The token-authenticated `GET /?t=TOKEN` serves a static drag-and-drop upload page; `POST /upload` requires the same token in `X-Upload-Token`. No unauthenticated route lists or reads files, and there is no file-download endpoint. Uploads are raw request bodies (one file per request) with `X-File-Name` and mandatory `Content-Length`; browser chunked uploads are rejected. Files are streamed in 64 KiB buffers, have a 512 MiB maximum, require an allowed audio extension, have path components stripped and dangerous filename characters replaced, and are collision-renamed rather than overwritten. Content type is mapped from the sanitized extension. The listener processes only one request at a time and uses a 30-second socket timeout.

HTTP is unencrypted. The random per-session token is intended to prevent casual unauthenticated LAN access, not to provide transport encryption against a hostile network observer. Do not use over public/untrusted Wi-Fi. Keeping this server bound to Wi-Fi only and user-controlled is intentional.

## Verification

The pure filename/content-type tests are in `WifiMusicUploadTest.kt`. Run them as part of the app's normal test suite when ready (`./gradlew :app:testDebugUnitTest`); this worker did not run Gradle. Manual device test: start the session while connected to Wi-Fi, open the displayed URL from a computer on the same network, upload a small audio file, verify the callback receives the new private file, then stop/dismiss and verify the URL no longer responds. Also test a network without Wi-Fi IPv4; the sheet should show a clear failure rather than silently exposing another interface.
