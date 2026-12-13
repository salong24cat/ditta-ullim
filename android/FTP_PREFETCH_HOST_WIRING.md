# FTP prefetch host wiring

`FtpBrowserDialog` now accepts `onPrefetchComplete: (List<File>) -> Unit`, with a default no-op so existing call sites continue compiling. **The current `MainActivity` call site does not pass this callback**, because host files are outside the assigned edit scope. Consequently, the new action downloads files durably and reports completion in the dialog, but does not automatically add them to the library/queue or persist `LocalTrack` records.

To integrate in `MainActivity` at the existing `FtpBrowserDialog(...)` call, pass:

```kotlin
onPrefetchComplete = { files ->
    val imported = files.map { file ->
        LocalTrack(
            uri = Uri.fromFile(file).toString(),
            title = file.name.substringBeforeLast('.').ifBlank { file.name },
            artist = "FTP offline",
            mimeType = audioMimeTypeForFileName(file.name),
            fileName = file.name
        )
    }
    persistPickedTracks(imported)
    notice = "FTP 오프라인 음악 ${imported.size}개를 보관함에 추가했습니다."
}
```

If the host's local-track URI conventions differ, use the same local-file URI form used by its existing import flow. Registration can be retried from the durable `filesDir/Music/FTP` files; prefetch itself does not add items to the queue. The downloaded content is app-private and is not visible to other apps or exposed as public shared storage.
