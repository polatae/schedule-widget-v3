package com.polatae.schedulewidget

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class ClassItem(
    val id: String = UUID.randomUUID().toString(),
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
    fun timeRangeStr(): String = String.format("%02d:%02d - %02d:%02d น.", startHour, startMin, endHour, endMin)
    fun shortRangeStr(): String = String.format("%02d:%02d-%02d:%02d", startHour, startMin, endHour, endMin)
    fun startStr(): String = String.format("%02d:%02d น.", startHour, startMin)
    fun shortStartStr(): String = String.format("%02d:%02d", startHour, startMin)
}

object ScheduleRepository {
    private const val PREFS_NAME = "schedule_widget_data_prefs"
    private const val KEY_CLASSES_JSON = "classes_json_v1"
    private const val KEY_TERM_LABEL = "term_label_v1"

    fun getTermLabel(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TERM_LABEL, "ภาค 2/2569") ?: "ภาค 2/2569"
    }

    fun setTermLabel(context: Context, label: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_TERM_LABEL, label.trim().ifEmpty { "ตารางเรียน" })
            .apply()
    }

    fun getAllClasses(context: Context): List<ClassItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CLASSES_JSON, null)
        if (raw == null) {
            val defaults = getDefaultSeedClasses()
            saveAllClasses(context, defaults)
            return defaults
        }
        return parseJson(raw)
    }

    fun getClassesForDay(context: Context, dayOfWeek: Int): List<ClassItem> {
        return getAllClasses(context)
            .filter { it.dayOfWeek == dayOfWeek }
            .sortedBy { it.startMinutes() }
    }

    fun upsertClass(context: Context, item: ClassItem) {
        val list = getAllClasses(context).toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx != -1) {
            list[idx] = item
        } else {
            list.add(item)
        }
        saveAllClasses(context, list)
    }

    fun deleteClass(context: Context, id: String) {
        val list = getAllClasses(context).filterNot { it.id == id }
        saveAllClasses(context, list)
    }

    fun resetToDefault(context: Context) {
        val defaults = getDefaultSeedClasses()
        saveAllClasses(context, defaults)
        setTermLabel(context, "ภาค 2/2569")
    }

    private fun saveAllClasses(context: Context, list: List<ClassItem>) {
        val arr = JSONArray()
        for (c in list) {
            val obj = JSONObject().apply {
                put("id", c.id)
                put("dayOfWeek", c.dayOfWeek)
                put("code", c.code)
                put("name", c.name)
                put("room", c.room)
                put("startHour", c.startHour)
                put("startMin", c.startMin)
                put("endHour", c.endHour)
                put("endMin", c.endMin)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_CLASSES_JSON, arr.toString())
            .apply()
    }

    private fun parseJson(raw: String): List<ClassItem> {
        val result = mutableListOf<ClassItem>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                result.add(
                    ClassItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        dayOfWeek = obj.getInt("dayOfWeek"),
                        code = obj.getString("code"),
                        name = obj.getString("name"),
                        room = obj.getString("room"),
                        startHour = obj.getInt("startHour"),
                        startMin = obj.getInt("startMin"),
                        endHour = obj.getInt("endHour"),
                        endMin = obj.getInt("endMin")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun getDefaultSeedClasses(): List<ClassItem> = listOf(
        ClassItem(dayOfWeek = Calendar.MONDAY, code = "CDM4215", name = "สื่อกับผู้มีชื่อเสียง", room = "SKB502", startHour = 11, startMin = 30, endHour = 13, endMin = 20),
        ClassItem(dayOfWeek = Calendar.TUESDAY, code = "CDM2403", name = "การสื่อสารเพื่อจัดการความสัมพันธ์", room = "VPB301", startHour = 9, startMin = 30, endHour = 11, endMin = 20),
        ClassItem(dayOfWeek = Calendar.TUESDAY, code = "CDM2104", name = "จริยธรรมนิเทศศาสตร์และสื่อดิจิทัล", room = "VPB201", startHour = 11, startMin = 30, endHour = 13, endMin = 20),
        ClassItem(dayOfWeek = Calendar.TUESDAY, code = "CDM2204", name = "หลักการข่าวดิจิทัล", room = "SKB503", startHour = 13, startMin = 30, endHour = 15, endMin = 20),
        ClassItem(dayOfWeek = Calendar.WEDNESDAY, code = "CDM2102", name = "ความคิดสร้างสรรค์และการเล่าเรื่อง", room = "BPB305", startHour = 9, startMin = 30, endHour = 11, endMin = 20),
        ClassItem(dayOfWeek = Calendar.WEDNESDAY, code = "CDM4213", name = "การสื่อสารในภาวะวิกฤติ", room = "SKB501", startHour = 11, startMin = 30, endHour = 13, endMin = 20),
        ClassItem(dayOfWeek = Calendar.THURSDAY, code = "CDM2402", name = "นวัตกรรมการสื่อประชาสัมพันธ์", room = "SKB503", startHour = 11, startMin = 30, endHour = 13, endMin = 20)
    )
}
