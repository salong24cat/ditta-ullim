package com.wavepocket.radio

internal data class AppDataSnapshotResolution(
    val data: AppData,
    val snapshotToRestore: String? = null,
    val corruptSnapshotToPreserve: String? = null,
    val restoredFromBackup: Boolean = false
)

internal fun resolveAppDataSnapshot(
    primarySnapshot: String?,
    backupSnapshot: String?,
    decode: (String) -> AppData?
): AppDataSnapshotResolution {
    if (primarySnapshot != null) {
        decode(primarySnapshot)?.let { return AppDataSnapshotResolution(data = it) }
    }
    if (backupSnapshot != null) {
        decode(backupSnapshot)?.let {
            return AppDataSnapshotResolution(
                data = it,
                snapshotToRestore = backupSnapshot,
                corruptSnapshotToPreserve = primarySnapshot,
                restoredFromBackup = true
            )
        }
    }
    return AppDataSnapshotResolution(
        data = AppData(),
        corruptSnapshotToPreserve = primarySnapshot
    )
}
