package eu.tutorials.waterlevelapp.model

import android.net.Uri
import androidx.core.net.toUri
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@Serializable
data class CapturedImageData(
    @Serializable(with = UriSerializer::class)
    val uri: Uri,
    val timestamp: Long = System.currentTimeMillis(),
    val siteId: String = "",
    val motionDetected: Boolean = false,
    val exifData: Map<String, String> = emptyMap(),
    val imageHash: String = "",
    val isLiveCapture: Boolean = true,
    val locationLatitude: Double? = null,
    val locationLongitude: Double? = null,
    val locationAccuracy: Float? = null,
    val distanceFromSite: Double? = null,
    val detectedWaterLevel: Double? = null,
    val confidence: Double? = null,
    val flow: String? = null,
    val turbidity: String? = null,
    val temperature: Double? = null,
    val remarks: String? = null
)

object UriSerializer : KSerializer<Uri> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Uri", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Uri) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Uri {
        return decoder.decodeString().toUri()
    }
}