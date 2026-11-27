package com.guard.lockscreen.model

import java.io.File

data class CaptureRecord(
    val file: File,
    val timestampMillis: Long,
    val formattedDateTime: String,
    val reasonLabel: String
)
