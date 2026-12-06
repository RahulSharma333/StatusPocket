package com.rahulsharma.statuspocket.models

import android.net.Uri

enum class StatusType {
    IMAGE, VIDEO
}

/** Which app's status folder the user is looking at. */
enum class StatusSource {
    WHATSAPP, BUSINESS
}

data class Status(
    val uri: Uri,
    val name: String,
    val type: StatusType,
    val mimeType: String,
    val size: Long,
    val lastModified: Long
)
