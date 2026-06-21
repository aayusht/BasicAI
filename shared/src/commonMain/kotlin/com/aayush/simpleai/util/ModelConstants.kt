package com.aayush.simpleai.util

const val MODEL_DOWNLOAD_URL_BASE = "https://pub-3a34fb0ad0e5481080bd9ede69248559.r2.dev"

enum class Model(
    val displayName: String,
    val urlSlug: String,
    val estimatedSizeBytes: Long,
    val requiredStorageBytes: Long,
    val requiredMemoryBytes: Long,
) {
    GEMMA_4_E4B_IT(
        displayName = "Gemma 4 E4B",
        urlSlug = "gemma-4-E4B-it.litertlm",
        estimatedSizeBytes = 4_192_000_000L,
        requiredStorageBytes = 6L * 1024 * 1024 * 1024,
        requiredMemoryBytes = 6L * 1024 * 1024 * 1024,
    ),
    GEMMA_12B_IT(
        displayName = "Gemma 12B",
        urlSlug = "gemma-4-12b-it.litertlm",
        estimatedSizeBytes = 6_926_000_000L,
        requiredStorageBytes = 8L * 1024 * 1024 * 1024,
        requiredMemoryBytes = 8L * 1024 * 1024 * 1024,
    )
}