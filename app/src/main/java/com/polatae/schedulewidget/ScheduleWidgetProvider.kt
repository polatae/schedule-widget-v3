package com.polatae.schedulewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

data class ClassItem(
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
    fun startStr(): String = String.format("%02d:%02d น.", startHour, startMin)
}

open class ScheduleWidgetProvider : AppWidgetProvider() {

    companion object {
        val scheduleMap: Map<Int, List<ClassItem>> = mapOf(
            Calendar.SUNDAY to emptyList(),
            Calendar.MONDAY to listOf(
                ClassItem("CDM4215", "สื่อกับผู้มีชื่อเสียง", "SKB502", 11, 30, 13, 20)
            ),
            Calendar.TUESDAY to listOf(
                ClassItem("CDM2403", "การสื่อสารเพื่อจัดการความสัมพันธ์", "VPB301", 9, 30, 11, 20),
                ClassItem("CDM2104", "จริยธรรมนิเทศศาสตร์และสื่อดิจิทัล", "VPB201", 11, 30, 13, 20),
                ClassItem("CDM2204", "หลักการข่าวดิจิทัล", "SKB503", 13, 30, 15, 20)
            ),
            Calendar.WEDNESDAY to listOf(
                ClassItem("CDM2102", "ความคิดสร้างสรรค์และการเล่าเรื่อง", "BPB305", 9, 30, 11, 20),
                ClassItem("CDM4213", "การสื่อสารในภาวะวิกฤติ", "SKB501", 11, 30, 13, 20)
            ),
            Calendar.THURSDAY to listOf(
                ClassItem("CDM2402", "นวัตกรรมการสื่อประชาสัมพันธ์", "SKB503", 11, 30, 13, 20)
            ),
            Calendar.FRIDAY to emptyList(),
            Calendar.SATURDAY to emptyList()
        )

        val thaiDays = mapOf(
            Calendar.SUNDAY to "วันอาทิตย์",
            Calendar.MONDAY to "วันจันทร์",
            Calendar.TUESDAY to "วันอังคาร",
            Calendar.WEDNESDAY to "วันพุธ",
            Calendar.THURSDAY to "วันพฤหัสบดี",
            Calendar.FRIDAY to "วันศุกร์",
            Calendar.SATURDAY to "วันเสาร์"
        )

        fun formatDuration(totalMins: Int, isCompact: Boolean): String {
            if (totalMins <= 0) return if (isCompact) "< 1 นาที" else "ไม่ถึง 1 นาที"
            val hrs = totalMins / 60
            val mins = totalMins % 60
            return when {
                hrs > 0 && mins > 0 -> "อีก $hrs ชม. $mins น."
                hrs > 0 -> "อีก $hrs ชม."
                else -> "อีก $mins นาที"
            }
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val largeIds = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in largeIds) {
                updateWidgetWithLayout(context, manager, id, R.layout.widget_schedule, isCompact = false)
            }
            val smallIds = manager.getAppWidgetIds(ComponentName(context, ScheduleWidgetSmallProvider::class.java))
            for (id in smallIds) {
                updateWidgetWithLayout(context, manager, id, R.layout.widget_schedule_4x1, isCompact = true)
            }
        }

        fun updateWidgetWithLayout(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            layoutResId: Int,
            isCompact: Boolean
        ) {
            val views = RemoteViews(context.packageName, layoutResId)
            val theme = ThemeHelper.resolveColors(context)
            val now = Calendar.getInstance()
            val dayOfWeek = now.get(Calendar.DAY_OF_WEEK)
            val currentMins = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val todayClasses = scheduleMap[dayOfWeek] ?: emptyList()

            // ตั้งสีพื้นหลังและข้อความตามธีมที่เลือก
            views.setInt(R.id.widget_root, "setBackgroundColor", theme.bgColor)
            views.setTextColor(R.id.tv_subject_title, theme.titleColor)
            views.setTextColor(R.id.tv_room_info, theme.subTextColor)

            if (!isCompact) {
                views.setTextColor(R.id.tv_day_label, theme.mutedTextColor)
                views.setTextColor(R.id.tv_time_range, theme.mutedTextColor)
                views.setInt(R.id.tv_status_badge, "setBackgroundResource", theme.badgeBgRes)
                views.setTextColor(R.id.tv_status_badge, theme.badgeTextColor)
            } else {
                views.setTextColor(R.id.tv_status_badge, theme.mutedTextColor)
            }

            // แตะที่วิดเจ็ตเพื่อเปิดหน้าแอปตั้งค่าสี (พร้อมรีเฟรชเวลาไปในตัว)
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val clickPending = PendingIntent.getActivity(
                context, appWidgetId, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, clickPending)

            // 1. กำลังเรียนอยู่
            val activeIndex = todayClasses.indexOfFirst { currentMins >= it.startMinutes() && currentMins < it.endMinutes() }
            if (activeIndex != -1) {
                val cls = todayClasses[activeIndex]
                val minsLeft = cls.endMinutes() - currentMins

                if (!isCompact) {
                    views.setTextViewText(R.id.tv_day_label, "${thaiDays[dayOfWeek]} • คาบที่ ${activeIndex + 1}/${todayClasses.size}")
                    views.setTextViewText(R.id.tv_time_range, "ภาค 2/2569")
                    views.setTextViewText(R.id.tv_room_info, "ห้อง ${cls.room}  |  ${cls.timeRangeStr()}")
                    views.setTextViewText(R.id.tv_countdown_text, "${formatDuration(minsLeft, false)} หมดเวลา")
                } else {
                    views.setTextViewText(R.id.tv_room_info, "${cls.room} • ${cls.timeRangeStr()}")
                    views.setTextViewText(R.id.tv_countdown_text, formatDuration(minsLeft, true))
                }

                views.setTextViewText(R.id.tv_status_badge, "กำลังเรียน")
                views.setTextColor(R.id.tv_status_badge, theme.accentColor)
                views.setTextViewText(R.id.tv_subject_title, "${cls.code} ${cls.name}")
                views.setTextColor(R.id.tv_countdown_text, theme.accentColor)
            } else {
                // 2. คาบต่อไปของวันนี้
                val nextIndex = todayClasses.indexOfFirst { currentMins < it.startMinutes() }
                if (nextIndex != -1) {
                    val cls = todayClasses[nextIndex]
                    val minsUntil = cls.startMinutes() - currentMins
                    val badgeText = if (nextIndex > 0) "พักเปลี่ยนคาบ" else "คาบต่อไป"

                    if (!isCompact) {
                        views.setTextViewText(R.id.tv_day_label, "${thaiDays[dayOfWeek]} • ${todayClasses.size} คาบ")
                        views.setTextViewText(R.id.tv_time_range, "ภาค 2/2569")
                        views.setTextViewText(R.id.tv_room_info, "ห้อง ${cls.room}  |  ${cls.timeRangeStr()}")
                        views.setTextViewText(R.id.tv_countdown_text, "${formatDuration(minsUntil, false)} เริ่มเรียน")
                    } else {
                        views.setTextViewText(R.id.tv_room_info, "${cls.room} • ${cls.timeRangeStr()}")
                        views.setTextViewText(R.id.tv_countdown_text, formatDuration(minsUntil, true))
                    }

                    views.setTextViewText(R.id.tv_status_badge, badgeText)
                    views.setTextViewText(R.id.tv_subject_title, "${cls.code} ${cls.name}")
                    views.setTextColor(R.id.tv_countdown_text, theme.accentColor)
                } else {
                    // 3. หมดคาบเรียนแล้ว หรือ วันหยุด
                    val badgeText = if (todayClasses.isNotEmpty()) "หมดคาบแล้ว" else "วันหยุด"
                    views.setTextViewText(R.id.tv_status_badge, badgeText)

                    var foundDay: Int? = null
                    var daysAhead = 1
                    for (i in 1..7) {
                        val checkDay = ((dayOfWeek - 1 + i) % 7) + 1
                        if (!scheduleMap[checkDay].isNullOrEmpty()) {
                            foundDay = checkDay
                            daysAhead = i
                            break
                        }
                    }

                    if (foundDay != null) {
                        val nextList = scheduleMap[foundDay]!!
                        val firstCls = nextList[0]
                        val prefix = if (daysAhead == 1) "พรุ่งนี้" else thaiDays[foundDay]
                        views.setTextViewText(R.id.tv_subject_title, "$prefix: ${firstCls.code} ${firstCls.name}")

                        if (!isCompact) {
                            views.setTextViewText(R.id.tv_day_label, thaiDays[dayOfWeek])
                            views.setTextViewText(R.id.tv_room_info, "ห้อง ${firstCls.room}  |  เริ่ม ${firstCls.startStr()}")
                            views.setTextViewText(R.id.tv_time_range, "รวม ${nextList.size} คาบ")
                        } else {
                            views.setTextViewText(R.id.tv_room_info, "${firstCls.room} • เริ่ม ${firstCls.startStr()}")
                        }
                    }

                    views.setTextViewText(R.id.tv_countdown_text, if (isCompact) "พักผ่อน" else "ไม่มีเรียนแล้ว")
                    views.setTextColor(R.id.tv_countdown_text, theme.mutedTextColor)
                }
            }

            val nextMinute = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 1)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 100)
            }
            scheduleNextMinuteUpdate(context, nextMinute.timeInMillis)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun scheduleNextMinuteUpdate(context: Context, triggerAtMillis: Long) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context, 999, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.set(AlarmManager.RTC, triggerAtMillis, pendingIntent)
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidgetWithLayout(context, appWidgetManager, appWidgetId, R.layout.widget_schedule, isCompact = false)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        updateAllWidgets(context)
    }
}
