package com.polatae.schedulewidget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class ClassItem(
    val id: String,
    val dayOfWeek: Int,
    val code: String,
    val name: String,
    val room: String,
    val startHour: Int,
    val startMin: Int,
    val endHour: Int,
    val endMin: Int
) {
    fun startMinutes(): Int = startHour * 60 + startMin
    fun endMinutes(): Int = endHour * 60 + endMin

    fun timeRangeStr(isEn: Boolean = false): String {
        val base = String.format("%02d:%02d - %02d:%02d", startHour, startMin, endHour, endMin)
        return if (isEn) base else "$base น."
    }

    fun shortRangeStr(): String {
        return String.format("%02d:%02d-%02d:%02d", startHour, startMin, endHour, endMin)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("dayOfWeek", dayOfWeek)
        put("code", code)
        put("name", name)
        put("room", room)
        put("startHour", startHour)
        put("startMin", startMin)
        put("endHour", endHour)
        put("endMin", endMin)
    }

    companion object {
        fun fromJson(obj: JSONObject): ClassItem = ClassItem(
            id = obj.optString("id", UUID.randomUUID().toString()),
            dayOfWeek = obj.optInt("dayOfWeek", Calendar.MONDAY),
            code = obj.optString("code", ""),
            name = obj.optString("name", ""),
            room = obj.optString("room", ""),
            startHour = obj.optInt("startHour", 9),
            startMin = obj.optInt("startMin", 30),
            endHour = obj.optInt("endHour", 11),
            endMin = obj.optInt("endMin", 20)
        )
    }
}

object ScheduleRepository {
    private const val PREFS_NAME = "schedule_data_prefs"
    private const val KEY_CLASSES_JSON = "classes_json"
    private const val KEY_INITIALIZED = "is_initialized_v3"
    private const val KEY_TERM_LABEL = "term_label"

    fun getTermLabel(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TERM_LABEL, "ภาค 2/2569") ?: "ภาค 2/2569"
    }

    fun setTermLabel(context: Context, label: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TERM_LABEL, label.trim().ifEmpty { "NowClass" }).apply()
    }

    fun getDefaultSeedClasses(): List<ClassItem> = listOf(
        ClassItem("seed_mon_1", Calendar.MONDAY, "CDM4215", "สื่อกับผู้มีชื่อเสียง", "SKB502", 11, 30, 13, 20),
        ClassItem("seed_tue_1", Calendar.TUESDAY, "CDM2403", "การสื่อสารเพื่อจัดการความสัมพันธ์", "VPB301", 9, 30, 11, 20),
        ClassItem("seed_tue_2", Calendar.TUESDAY, "CDM2104", "จริยธรรมนิเทศศาสตร์และสื่อดิจิทัล", "VPB201", 11, 30, 13, 20),
        ClassItem("seed_tue_3", Calendar.TUESDAY, "CDM2204", "หลักการข่าวดิจิทัล", "SKB503", 13, 30, 15, 20),
        ClassItem("seed_wed_1", Calendar.WEDNESDAY, "CDM2102", "ความคิดสร้างสรรค์สำหรับสื่อดิจิทัล", "BPB305", 9, 30, 11, 20),
        ClassItem("seed_wed_2", Calendar.WEDNESDAY, "CDM4213", "การสื่อสารการตลาดเพื่อสังคม", "SKB501", 11, 30, 13, 20),
        ClassItem("seed_thu_1", Calendar.THURSDAY, "CDM2402", "การสื่อสารในองค์การสมัยใหม่", "PRB406", 13, 30, 15, 20)
    )

    fun getAllClasses(context: Context): List<ClassItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_INITIALIZED, false)) {
            val defaults = getDefaultSeedClasses()
            saveAllClasses(context, defaults)
            prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
            return defaults
        }
        val raw = prefs.getString(KEY_CLASSES_JSON, "[]") ?: "[]"
        val list = mutableListOf<ClassItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                list.add(ClassItem.fromJson(arr.getJSONObject(i)))
            }
        } catch (_: Exception) {
        }
        return list
    }

    fun getClassesForDay(context: Context, dayOfWeek: Int): List<ClassItem> {
        return getAllClasses(context)
            .filter { it.dayOfWeek == dayOfWeek }
            .sortedBy { it.startMinutes() }
    }

    fun saveAllClasses(context: Context, list: List<ClassItem>) {
        val arr = JSONArray()
        for (item in list) {
            arr.put(item.toJson())
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CLASSES_JSON, arr.toString()).apply()
    }

    fun commitBatchChanges(context: Context, classes: List<ClassItem>, termLabel: String) {
        saveAllClasses(context, classes)
        setTermLabel(context, termLabel)
    }

    fun exportToJsonString(context: Context): String {
        val root = JSONObject()
        root.put("app", "NowClass")
        root.put("version", "5.5")
        root.put("termLabel", getTermLabel(context))
        val arr = JSONArray()
        for (cls in getAllClasses(context)) {
            arr.put(cls.toJson())
        }
        root.put("classes", arr)
        return root.toString(2)
    }

    fun parseImportJson(jsonStr: String): Pair<String, List<ClassItem>>? {
        return try {
            val root = JSONObject(jsonStr)
            val term = root.optString("termLabel", "ภาคเรียนใหม่").ifEmpty { "ภาคเรียนใหม่" }
            val arr = root.getJSONArray("classes")
            val imported = mutableListOf<ClassItem>()
            for (i in 0 until arr.length()) {
                imported.add(ClassItem.fromJson(arr.getJSONObject(i)))
            }
            Pair(term, imported)
        } catch (_: Exception) {
            null
        }
    }
}
