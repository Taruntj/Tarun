package com.busyledger.app.data.remote

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class AiLogoRequest(
    val businessName: String,
    val tagline: String,
    val industry: String,
    val style: String, // Minimalist, Emblem/Badge, Modern Text/Monogram, Geometric
    val primaryHex: String = "#1E3A8A"
)

data class GeneratedLogoOption(
    val id: String,
    val styleLabel: String,
    val pngBytes: ByteArray
)

/**
 * Routes AI Logo generation (Gemini / Imagen) through a secure backend proxy.
 * NEVER hardcode Gemini/Imagen API keys in the Android APK.
 */
@Singleton
class AiLogoProxyClient @Inject constructor() {
    private val httpClient = OkHttpClient()

    suspend fun generateLogos(
        request: AiLogoRequest,
        proxyEndpointUrl: String = "https://api.busyledger.example.com/v1/logos/generate",
        userSessionJwt: String? = null
    ): Result<List<GeneratedLogoOption>> = withContext(Dispatchers.IO) {
        try {
            val payload = JSONObject().apply {
                put("businessName", request.businessName)
                put("tagline", request.tagline)
                put("industry", request.industry)
                put("style", request.style)
                put("primaryColor", request.primaryHex)
                put("count", 4)
            }

            if (userSessionJwt.isNullOrBlank()) {
                // Offline / local preview fallback when backend proxy is not yet connected
                return@withContext Result.success(generateLocalPreviewLogos(request))
            }

            val req = Request.Builder()
                .url(proxyEndpointUrl)
                .addHeader("Authorization", "Bearer $userSessionJwt")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.success(generateLocalPreviewLogos(request))
                }
                val body = JSONObject(resp.body?.string().orEmpty())
                val arr = body.optJSONArray("options") ?: JSONArray()
                val out = mutableListOf<GeneratedLogoOption>()
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val b64 = item.getString("pngBase64")
                    out += GeneratedLogoOption(
                        id = item.optString("id", "opt_$i"),
                        styleLabel = item.optString("label", "Option ${i + 1}"),
                        pngBytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    )
                }
                Result.success(if (out.isEmpty()) generateLocalPreviewLogos(request) else out)
            }
        } catch (_: Exception) {
            Result.success(generateLocalPreviewLogos(request))
        }
    }

    private fun generateLocalPreviewLogos(request: AiLogoRequest): List<GeneratedLogoOption> {
        val initials = request.businessName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "BL" }

        val palettes = listOf(
            "Minimalist" to Color.parseColor("#1E3A8A"),
            "Emblem" to Color.parseColor("#059669"),
            "Monogram" to Color.parseColor("#0F172A"),
            "Geometric" to Color.parseColor("#881337")
        )

        return palettes.mapIndexed { idx, (label, color) ->
            val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            when (idx) {
                0 -> canvas.drawRoundRect(64f, 64f, 448f, 448f, 80f, 80f, bgPaint)
                1 -> canvas.drawCircle(256f, 256f, 196f, bgPaint)
                2 -> {
                    bgPaint.style = Paint.Style.STROKE
                    bgPaint.strokeWidth = 24f
                    canvas.drawRect(72f, 72f, 440f, 440f, bgPaint)
                }
                else -> {
                    canvas.save()
                    canvas.rotate(45f, 256f, 256f)
                    canvas.drawRoundRect(110f, 110f, 402f, 402f, 36f, 36f, bgPaint)
                    canvas.restore()
                }
            }

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = if (idx == 2) color else Color.WHITE
                textSize = 150f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val yOffset = 256f - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(initials, 256f, yOffset, textPaint)

            val stream = java.io.ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
            GeneratedLogoOption("preview_$idx", "$label (${request.industry})", stream.toByteArray())
        }
    }
}
