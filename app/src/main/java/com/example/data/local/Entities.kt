package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PickStatus(val dbValue: String, val labelVi: String) {
    PENDING("PENDING", "Chờ chấm"),
    PASSED("PASSED", "Đạt"),
    REVIEW("REVIEW", "Cần ôn"),
    ABSENT("ABSENT", "Vắng");

    companion object {
        fun fromDb(value: String): PickStatus =
            entries.firstOrNull { it.dbValue == value } ?: PENDING
    }
}

enum class PickMode(val dbValue: String, val labelVi: String, val shortLabel: String) {
    CAMERA_FAIR("CAMERA_FAIR", "Ngẫu nhiên công bằng", "Công bằng"),
    CAMERA_BACK_ROW("CAMERA_BACK_ROW", "Ưu tiên bàn cuối", "Bàn cuối"),
    ROSTER("ROSTER", "Danh sách lớp", "Danh sách"),
    SHEET_AI("SHEET_AI", "Quét danh sách AI", "Quét ảnh");

    companion object {
        fun fromDb(value: String): PickMode =
            entries.firstOrNull { it.dbValue == value } ?: CAMERA_FAIR
    }
}

@Entity(tableName = "pick_history")
data class PickRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val label: String,
    val positionHint: String,
    val subject: String,
    val mode: String,
    val callout: String,
    val question: String,
    val status: String = PickStatus.PENDING.dbValue,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "students")
data class StudentEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val isCalled: Boolean = false,
    val isAbsent: Boolean = false,
    val lastCalledAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
