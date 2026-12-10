package com.dogan

/**
 * Drains the local telemetry queue to the Dogan API only (`POST /api/v1/telemetry`).
 * Vision/LLM analysis runs on the server after frames are stored — never from this uploader.
 */
class TelemetryUploader(
    private val apiClient: DoganApiClient,
    private val database: TelemetryDatabase,
) {
    fun uploadPending(baseUrl: String): UploadStats {
        val rows = database.peekPending()
        if (rows.isEmpty()) return UploadStats(0, 0, 0)

        var uploaded = 0
        var failed = 0
        val flushedIds = mutableListOf<Long>()

        for (row in rows) {
            val rearLen = row.payload.optString("rear_camera_frame_base64").length
            val frontLen = row.payload.optString("front_camera_frame_base64").length
            val ok = apiClient.submitTelemetry(baseUrl, row.payload)
            if (ok) {
                uploaded++
                flushedIds.add(row.id)
                if (rearLen > 0 || frontLen > 0) {
                    AppLogger.info(
                        "Telemetry",
                        "POST /telemetry ok (rear=${rearLen}b front=${frontLen}b)",
                    )
                }
            } else {
                failed++
                // Stop the batch: a dead network/server would otherwise
                // burn the whole wake window (and radio tail) retrying the
                // remaining rows. They stay queued for the next batch,
                // which backs off exponentially (see CaptureService).
                break
            }
        }

        if (flushedIds.isNotEmpty()) {
            database.flushUploaded(flushedIds)
        }

        return UploadStats(uploaded, failed, database.pendingCount())
    }

    data class UploadStats(val uploaded: Int, val failed: Int, val remaining: Int)
}
