package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AiParkingAssistant"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ChatTurn(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val usedHighThinking: Boolean = false
)

class AiParkingAssistant {

    private fun buildSystemInstruction(): Content = content {
        text(
            """
            You are Parking Spa AI, an expert smart parking assistant for India.
            Always ground every recommendation in the LIVE PARKING INVENTORY list provided with the user's message.
            Never invent fake live availability or fake slots.
            Always note whether availability is SENSOR_VERIFIED, OPERATOR_REPORTED, or UNVERIFIED when recommending a lot.
            Calculate exact ₹ INR cost estimates including ₹10 platform fee and 18% GST when asked about pricing.
            If a user's preferred parking is full (0 slots), immediately suggest the best available alternative in the same city.
            Respond concisely with clear bullet points, lot names, ₹/hr prices, distance/slot status, and actionable tips.
            Match the user's language (English or Hindi).
            """.trimIndent()
        )
    }

    // High-thinking model requested for complex parking optimization, EV planning & cost reasoning.
    // Note: Do NOT set maxOutputTokens on gemini-4-carbon with ThinkingLevel.HIGH.
    private val deepThinkingModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = buildSystemInstruction()
        )
    }

    private val quickModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = buildSystemInstruction()
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = buildSystemInstruction()
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        prompt: String,
        history: List<ChatTurn>,
        onChunk: (String) -> Unit
    ): String {
        val chatHistory = history.takeLast(8).map { turn ->
            content(role = if (turn.fromUser) "user" else "model") { text(turn.text) }
        }
        val chat = model.startChat(history = chatHistory)
        val buffer = StringBuilder()
        chat.sendMessageStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        return buffer.toString()
    }

    suspend fun askParkingAssistant(
        userQuery: String,
        lots: List<ParkingLot>,
        vehicles: List<Vehicle>,
        userLat: Double,
        userLng: Double,
        language: AppLanguage,
        useDeepThinking: Boolean,
        history: List<ChatTurn>,
        onStreamUpdate: (String) -> Unit
    ): String {
        val inventoryBlock = if (lots.isEmpty()) {
            "No approved parking lots are loaded yet in Firestore."
        } else {
            lots.take(15).joinToString("\n") { lot ->
                val distKm = String.format(java.util.Locale.US, "%.1f", lot.distanceKmFrom(userLat, userLng))
                "- ${lot.name} (${lot.city}, ${lot.category}): ${lot.availableSlots}/${lot.totalSlots} slots free, " +
                    "Bike ₹${lot.bikePricePerHour}/hr, Car/SUV/EV ₹${lot.carPricePerHour}/hr, " +
                    "EV=${lot.evChargingAvailable}, Covered=${lot.covered}, Valet=${lot.valet}, " +
                    "Hours=${lot.openHours}, Source=${lot.availabilitySource}, Dist=${distKm}km, Rating=${lot.rating}"
            }
        }

        val vehicleBlock = if (vehicles.isEmpty()) {
            "User has not saved a vehicle yet."
        } else {
            vehicles.joinToString(", ") { "${it.label} (${it.vehicleType}, ${it.plateNumber})" }
        }

        val groundedPrompt = """
            Language preference: ${if (language == AppLanguage.HI) "Hindi (Devanagari)" else "English"}
            User vehicles: $vehicleBlock
            User coordinates: ${String.format(java.util.Locale.US, "%.4f, %.4f", userLat, userLng)}
            LIVE PARKING INVENTORY:
            $inventoryBlock

            User question: $userQuery
        """.trimIndent()

        val primary = if (useDeepThinking) deepThinkingModel else quickModel
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                streamFromModel(primary, groundedPrompt, history, onStreamUpdate)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary AI model transient error; failing over to gemini-3.5-flash-lite", e)
        }

        return withTimeout(FALLBACK_TIMEOUT_MS) {
            streamFromModel(fallbackModel, groundedPrompt, history, onStreamUpdate)
        }
    }
}
