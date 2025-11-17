package eu.tutorials.waterlevelapp.sync

import eu.tutorials.waterlevelapp.model.CapturedImageData
import kotlinx.serialization.Serializable

@Serializable
data class CompositeSubmission(
    val capturedImageData: CapturedImageData,
    val userId: String,
    val readingId: String,
    val waterLevel: Double? = null,
    val notes: String? = null,
    val weatherCondition: String? = null,
    val flowRate: Double? = null
)