package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val TAG = "ClassroomAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class NormalizedBox(
    val yMin: Float,
    val xMin: Float,
    val yMax: Float,
    val xMax: Float
) {
    val isValid: Boolean
        get() = xMax > xMin + 10f && yMax > yMin + 10f
}

data class DetectedStudent(
    val id: Int,
    val label: String,
    val description: String,
    val rowZone: String, // FRONT, MIDDLE, BACK
    val box: NormalizedBox,
    val callout: String,
    val question: String
)

data class ClassroomAnalysisResult(
    val sceneSummary: String,
    val students: List<DetectedStudent>,
    val isSheetDetected: Boolean = false
)

data class RosterScanResult(
    val names: List<String>,
    val note: String
)

data class CalloutResult(
    val callout: String,
    val question: String
)

class ClassroomAiService {

    private val classroomSchema = Schema.obj(
        properties = mapOf(
            "sceneSummary" to Schema.string(
                description = "Tóm tắt ngắn gọn bức ảnh lớp học bằng tiếng Việt (ví dụ: Phát hiện 8 bạn đang ngồi học)"
            ),
            "isAttendanceSheet" to Schema.boolean(
                description = "true nếu ảnh là danh sách viết tay/in tên học sinh thay vì ảnh chụp người"
            ),
            "candidates" to Schema.array(
                description = "Danh sách tất cả học sinh/người nhìn thấy rõ trong ảnh",
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(
                            description = "Tên ngắn gọn như 'Bạn số 1', hoặc tên đọc được trên bảng tên/danh sách"
                        ),
                        "description" to Schema.string(
                            description = "Mô tả vị trí và đặc điểm dễ nhận diện bằng tiếng Việt (màu áo, vị trí bàn, trái/phải/giữa)"
                        ),
                        "rowZone" to Schema.enumeration(
                            values = listOf("FRONT", "MIDDLE", "BACK"),
                            description = "Vị trí hàng ghế trong lớp học"
                        ),
                        "yMin" to Schema.integer(description = "Tọa độ cạnh trên 0..1000"),
                        "xMin" to Schema.integer(description = "Tọa độ cạnh trái 0..1000"),
                        "yMax" to Schema.integer(description = "Tọa độ cạnh dưới 0..1000"),
                        "xMax" to Schema.integer(description = "Tọa độ cạnh phải 0..1000"),
                        "callout" to Schema.string(
                            description = "Lời mời lên trả bài vui vẻ, tích cực, tự nhiên bằng tiếng Việt (1 câu ngắn)"
                        ),
                        "question" to Schema.string(
                            description = "1 câu hỏi khởi động ngắn gọn đúng môn học đã chọn bằng tiếng Việt"
                        )
                    )
                )
            )
        )
    )

    private val rosterScanSchema = Schema.obj(
        properties = mapOf(
            "names" to Schema.array(
                items = Schema.string(),
                description = "Danh sách họ tên học sinh đọc được từ ảnh (mỗi phần tử 1 tên đầy đủ)"
            ),
            "note" to Schema.string(
                description = "Ghi chú ngắn gọn bằng tiếng Việt về chất lượng ảnh hoặc số lượng tên đọc được"
            )
        )
    )

    private val calloutSchema = Schema.obj(
        properties = mapOf(
            "callout" to Schema.string(
                description = "Lời mời học sinh trả bài vui vẻ, thân thiện bằng tiếng Việt (1 câu)"
            ),
            "question" to Schema.string(
                description = "1 câu hỏi khởi động ngắn gọn liên quan môn học bằng tiếng Việt"
            )
        )
    )

    private fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 8192
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryClassroomModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, classroomSchema, maxTokens = 8192)
    }
    private val fallbackClassroomModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, classroomSchema, maxTokens = 8192)
    }

    private val primaryRosterModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, rosterScanSchema, maxTokens = 8192)
    }
    private val fallbackRosterModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, rosterScanSchema, maxTokens = 8192)
    }

    private val primaryCalloutModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, calloutSchema, maxTokens = 4096)
    }
    private val fallbackCalloutModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, calloutSchema, maxTokens = 4096)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeClassroomPhoto(
        bitmap: Bitmap,
        subject: String
    ): ClassroomAnalysisResult {
        val cleanSubject = subject.ifBlank { "kiến thức chung" }
        val promptText = """
            Bạn là trợ lý giáo viên thông minh giúp chọn ngẫu nhiên học sinh trả bài.
            Hãy quan sát kỹ bức ảnh này và liệt kê TẤT CẢ học sinh/người nhìn thấy rõ trong ảnh (hoặc tên người nếu đây là ảnh danh sách giấy/bảng).
            Với mỗi người nhìn thấy:
            - Trả về khung tọa độ chuẩn hóa yMin, xMin, yMax, xMax trong khoảng 0 đến 1000 bao trọn vùng khuôn mặt và phần vai/thân trên để vẽ khung Spotlight chính xác.
            - Đánh nhãn label ngắn gọn ("Bạn số 1", "Bạn số 2"... hoặc tên thật nếu ảnh là danh sách viết/in).
            - Mô tả description cực kỳ dễ nhận diện để cả lớp biết ngay là ai (ví dụ: "Bạn áo trắng đeo kính ngồi bàn đầu bên trái").
            - Phân loại rowZone là FRONT (gần camera/bàn đầu), MIDDLE (giữa), hoặc BACK (xa camera/bàn cuối).
            - Viết 1 câu callout mời trả bài vui vẻ, khích lệ (không trêu chọc ác ý, không phán xét ngoại hình).
            - Gợi ý 1 câu question khởi động ngắn gọn, thú vị thuộc môn "$cleanSubject".
            Lưu ý quan trọng: Không tự chọn người thay ứng dụng — hãy liệt kê ĐẦY ĐỦ tất cả mọi người có trong ảnh để ứng dụng quay ngẫu nhiên công bằng.
            Nếu không thấy người nào trong ảnh (và cũng không phải danh sách tên), trả về mảng candidates rỗng và giải thích trong sceneSummary.
            Trả về đúng schema JSON, tất cả văn bản bằng tiếng Việt tự nhiên.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryClassroomModel,
            fallback = fallbackClassroomModel
        ) { model ->
            val input = content {
                image(bitmap)
                text(promptText)
            }
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI không trả về dữ liệu. Vui lòng thử chụp lại rõ hơn.")
        }

        val json = JSONObject(jsonString)
        val summary = json.optString("sceneSummary", "Đã phân tích ảnh lớp học")
        val isSheet = json.optBoolean("isAttendanceSheet", false)
        val array = json.optJSONArray("candidates")

        val students = mutableListOf<DetectedStudent>()
        if (array != null) {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val yMin = item.optDouble("yMin", 150.0).toFloat().coerceIn(0f, 990f)
                val xMin = item.optDouble("xMin", 150.0).toFloat().coerceIn(0f, 990f)
                val yMax = item.optDouble("yMax", 650.0).toFloat().coerceIn(yMin + 10f, 1000f)
                val xMax = item.optDouble("xMax", 450.0).toFloat().coerceIn(xMin + 10f, 1000f)

                students.add(
                    DetectedStudent(
                        id = i + 1,
                        label = item.optString("label", "Bạn số ${i + 1}").ifBlank { "Bạn số ${i + 1}" },
                        description = item.optString("description", "Thành viên trong ảnh"),
                        rowZone = item.optString("rowZone", "MIDDLE").uppercase(),
                        box = NormalizedBox(yMin, xMin, yMax, xMax),
                        callout = item.optString(
                            "callout",
                            "Xin mời bạn tự tin chia sẻ câu trả lời của mình nhé!"
                        ),
                        question = item.optString(
                            "question",
                            "Em hãy tóm tắt nhanh một ý chính em nhớ nhất từ bài học hôm trước nhé?"
                        )
                    )
                )
            }
        }

        return ClassroomAnalysisResult(
            sceneSummary = summary,
            students = students,
            isSheetDetected = isSheet
        )
    }

    suspend fun extractNamesFromSheet(bitmap: Bitmap): RosterScanResult {
        val promptText = """
            Hãy đọc tất cả họ tên học sinh/thành viên có trong ảnh danh sách, sổ điểm danh, vở ghi hoặc bảng này.
            - Giữ nguyên dấu tiếng Việt chính xác.
            - Loại bỏ số thứ tự, ngày tháng, tiêu đề cột, ghi chú điểm số.
            - Nếu không đọc được tên nào rõ ràng, trả về mảng names rỗng và ghi rõ lý do trong note.
            Trả về đúng định dạng JSON.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryRosterModel,
            fallback = fallbackRosterModel
        ) { model ->
            val input = content {
                image(bitmap)
                text(promptText)
            }
            val buffer = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI không trả về danh sách tên.")
        }

        val json = JSONObject(jsonString)
        val note = json.optString("note", "")
        val namesArray = json.optJSONArray("names")
        val names = mutableListOf<String>()
        if (namesArray != null) {
            for (i in 0 until namesArray.length()) {
                val n = namesArray.optString(i).trim()
                if (n.isNotEmpty()) names.add(n)
            }
        }
        return RosterScanResult(names = names.distinctBy { it.lowercase() }, note = note)
    }

    suspend fun generateCallout(studentName: String, subject: String): CalloutResult {
        val cleanSubject = subject.ifBlank { "bài học hôm nay" }
        val promptText = """
            Học sinh "$studentName" vừa được chọn ngẫu nhiên lên trả bài môn "$cleanSubject".
            Hãy tạo:
            - callout: 1 câu lời mời vui vẻ, khích lệ, tự nhiên như thầy cô Việt Nam đang gọi học sinh.
            - question: 1 câu hỏi khởi động nhanh, thú vị, ngắn gọn thuộc môn "$cleanSubject".
            Trả về đúng schema JSON.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryCalloutModel,
            fallback = fallbackCalloutModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI không trả về lời gọi.")
        }

        val json = JSONObject(jsonString)
        return CalloutResult(
            callout = json.optString("callout", "Mời $studentName tự tin trả bài nhé!"),
            question = json.optString("question", "Em hãy nêu một kiến thức ấn tượng nhất trong bài vừa qua?")
        )
    }
}
