package com.rahulsharma.statuspocket.models

import android.net.Uri

enum class StatusType {
    IMAGE, VIDEO
}

data class Status(
    val uri: Uri,
    val name: String,
    val type: StatusType,
    val size: Long,
    val lastModified: Long
)
