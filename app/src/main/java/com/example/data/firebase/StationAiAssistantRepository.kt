package com.example.data.firebase

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "StationAiAssistant"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val AI_TIMEOUT_MILLIS = 60_000L

data class AiAssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

class StationAiAssistantRepository {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.4f
                maxOutputTokens = 900
            },
            systemInstruction = content {
                text(
                    "أنت المساعد الذكي لتطبيق «سوبرا» (محطة سجاد آرو لتنقية وتجهيز مياه الخزانات). " +
                        "أجب باللغة العربية الواضحة والبسيطة والمباشرة بلهجة عملية مفيدة لمشغل المحطة. " +
                        "اعتمد فقط على بيانات المحطة المرسلة لك (الاشتراكات، مواعيد التجهيز، الفلاتر، الغسيل الكيميائي، فحص TDS، والمستحقات) " +
                        "ورتّب الأولويات عملياً بدون إطالة."
                )
            }
        )
    }

    fun generateDailyBriefingStream(stationContext: String): Flow<String> = flow {
        val prompt = buildString {
            appendLine("بناءً على بيانات المحطة التالية، قدّم ملخصاً عملياً للشغل اليومي مرتباً بالأولوية:")
            appendLine("1. الأمور العاجلة فوراً (اشتراكات منتهية، TDS مرتفع، صيانة/فلاتر متأخرة).")
            appendLine("2. مهام اليوم (الاشتراكات التي قربت تنتهي خلال 3 أيام، الترسة/التجهيز المستحق).")
            appendLine("3. نصيحة سريعة لتحسين متابعة التحصيل أو الصيانة.")
            appendLine()
            append(stationContext)
        }
        val accumulated = StringBuilder()
        withTimeout(AI_TIMEOUT_MILLIS) {
            model.generateContentStream(prompt).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("لم يُرجع المساعد الذكي نصاً. يرجى المحاولة مرة أخرى.")
        }
    }

    fun askQuestionStream(
        stationContext: String,
        question: String,
        recentHistory: List<AiAssistantMessage>
    ): Flow<String> = flow {
        val historyText = recentHistory.takeLast(6).joinToString("\n") { msg ->
            val role = if (msg.isUser) "المشغل" else "المساعد"
            "$role: ${msg.text}"
        }
        val prompt = buildString {
            appendLine("بيانات المحطة الحالية:")
            appendLine(stationContext)
            if (historyText.isNotBlank()) {
                appendLine()
                appendLine("سياق المحادثة السابقة:")
                appendLine(historyText)
            }
            appendLine()
            appendLine("سؤال المشغل الحالي: $question")
        }
        val accumulated = StringBuilder()
        withTimeout(AI_TIMEOUT_MILLIS) {
            model.generateContentStream(prompt).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("لم يُرجع المساعد الذكي إجابة. يرجى إعادة المحاولة.")
        }
    }

    companion object {
        fun isNetworkAvailable(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val activeNetwork = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        fun formatAiErrorMessage(error: Throwable): String {
            if (error is CancellationException && error !is TimeoutCancellationException) {
                throw error
            }
            Log.e(TAG, "Firebase AI call failed", error)
            return when (error) {
                is TimeoutCancellationException ->
                    "انتهت مهلة الاتصال بالمساعد الذكي (60 ثانية). يمكنك الاعتماد على الملخص المحلي أو المحاولة مجدداً."
                else -> {
                    val raw = error.localizedMessage.orEmpty()
                    if (raw.contains("Unable to resolve host", ignoreCase = true) ||
                        raw.contains("network", ignoreCase = true) ||
                        raw.contains("UNAVAILABLE", ignoreCase = true)
                    ) {
                        "لا يوجد اتصال بالإنترنت حالياً. الملخص والتنبيهات المحلية تعمل بالكامل بدون إنترنت."
                    } else {
                        raw.ifBlank { "تعذر الاتصال بالمساعد الذكي السحابي." }
                    }
                }
            }
        }
    }
}
