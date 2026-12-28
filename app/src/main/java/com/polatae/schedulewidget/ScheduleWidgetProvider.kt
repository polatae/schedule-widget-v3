package com.polatae.schedulewidget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

open class ScheduleWidgetProvider : AppWidgetProvider() {

    companion object {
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

        fun buildTextProgressBar(percent: Int): String {
            val clamped = percent.coerceIn(0, 100)
            val totalBlocks = 12
            val filled = (clamped * totalBlocks) / 100
            val bar = "▰".repeat(filled) + "▱".repeat(totalBlocks - filled)
            return "$bar  $clamped%"
        }

        fun findNextSchoolDay(context: Context, dayOfWeek: Int): Pair<Int, List<ClassItem>>? {
            for (i in 1..7) {
                val checkDay = ((dayOfWeek - 1 + i) % 7) + 1
                val list = ScheduleRepository.getClassesForDay(context, checkDay)
                if (list.isNotEmpty()) {
                    return Pair(i, list)
                }
            }
            return null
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
            val termLabel = ScheduleRepository.getTermLabel(context)
            val now = Calendar.getInstance()
            val dayOfWeek = now.get(Calendar.DAY_OF_WEEK)
            val currentMins = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val todayClasses = ScheduleRepository.getClassesForDay(context, dayOfWeek)

            views.setInt(R.id.widget_root, "setBackgroundColor", theme.bgColor)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val clickPending = PendingIntent.getActivity(
                context, appWidgetId, openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, clickPending)

            val activeIndex = todayClasses.indexOfFirst { currentMins >= it.startMinutes() && currentMins < it.endMinutes() }
            val nextIndex = todayClasses.indexOfFirst { currentMins < it.startMinutes() }

            if (isCompact) {
                views.setTextColor(R.id.tv_subject_title, theme.titleColor)
                views.setTextColor(R.id.tv_room_info, theme.subTextColor)
                views.setTextColor(R.id.tv_status_badge, theme.mutedTextColor)

                if (activeIndex != -1) {
                    val cls = todayClasses[activeIndex]
                    val minsLeft = cls.endMinutes() - currentMins
                    views.setTextViewText(R.id.tv_status_badge, "กำลังเรียน")
                    views.setTextColor(R.id.tv_status_badge, theme.accentColor)
                    views.setTextViewText(R.id.tv_subject_title, "${cls.code} ${cls.name}")
                    views.setTextViewText(R.id.tv_room_info, "${cls.room} • ${cls.timeRangeStr()}")
                    views.setTextViewText(R.id.tv_countdown_text, formatDuration(minsLeft, true))
                    views.setTextColor(R.id.tv_countdown_text, theme.accentColor)
                } else if (nextIndex != -1) {
                    val cls = todayClasses[nextIndex]
                    val minsUntil = cls.startMinutes() - currentMins
                    views.setTextViewText(R.id.tv_status_badge, if (nextIndex > 0) "พักเปลี่ยนคาบ" else "คาบต่อไป")
                    views.setTextViewText(R.id.tv_subject_title, "${cls.code} ${cls.name}")
                    views.setTextViewText(R.id.tv_room_info, "${cls.room} • ${cls.timeRangeStr()}")
                    views.setTextViewText(R.id.tv_countdown_text, formatDuration(minsUntil, true))
                    views.setTextColor(R.id.tv_countdown_text, theme.accentColor)
                } else {
                    val badgeText = if (todayClasses.isNotEmpty()) "หมดคาบแล้ว" else "วันหยุด"
                    views.setTextViewText(R.id.tv_status_badge, badgeText)
                    val nextDayPair = findNextSchoolDay(context, dayOfWeek)
                    if (nextDayPair != null) {
                        val (daysAhead, nextList) = nextDayPair
                        val firstCls = nextList[0]
                        val targetDay = ((dayOfWeek - 1 + daysAhead) % 7) + 1
                        val prefix = if (daysAhead == 1) "พรุ่งนี้" else thaiDays[targetDay]
                        views.setTextViewText(R.id.tv_subject_title, "$prefix: ${firstCls.code} ${firstCls.name}")
                        views.setTextViewText(R.id.tv_room_info, "${firstCls.room} • ${firstCls.timeRangeStr()}")
                    } else {
                        views.setTextViewText(R.id.tv_subject_title, "ยังไม่มีรายวิชาในตาราง")
                        views.setTextViewText(R.id.tv_room_info, "แตะเพื่อเพิ่มรายวิชา")
                    }
                    views.setTextViewText(R.id.tv_countdown_text, "พักผ่อน")
                    views.setTextColor(R.id.tv_countdown_text, theme.mutedTextColor)
                }
            } else {
                views.setTextColor(R.id.tv_day_label, theme.mutedTextColor)
                views.setTextColor(R.id.tv_time_range, theme.mutedTextColor)
                views.setInt(R.id.tv_status_badge, "setBackgroundResource", theme.badgeBgRes)
                views.setTextColor(R.id.tv_status_badge, theme.badgeTextColor)

                if (activeIndex != -1) {
                    val cls = todayClasses[activeIndex]
                    val minsLeft = cls.endMinutes() - currentMins
                    views.setTextViewText(R.id.tv_day_label, "${thaiDays[dayOfWeek]} • คาบที่ ${activeIndex + 1}/${todayClasses.size}")
                    views.setTextViewText(R.id.tv_time_range, termLabel)
                    views.setTextViewText(R.id.tv_status_badge, "กำลังเรียน")
                    views.setTextColor(R.id.tv_status_badge, theme.accentColor)
                    views.setTextViewText(R.id.tv_countdown_text, "${formatDuration(minsLeft, false)} หมดเวลา")
                    views.setTextColor(R.id.tv_countdown_text, theme.accentColor)
                } else if (nextIndex != -1) {
                    val cls = todayClasses[nextIndex]
                    val minsUntil = cls.startMinutes() - currentMins
                    views.setTextViewText(R.id.tv_day_label, "${thaiDays[dayOfWeek]} • ${todayClasses.size} คาบ")
                    views.setTextViewText(R.id.tv_time_range, termLabel)
                    views.setTextViewText(R.id.tv_status_badge, if (nextIndex > 0) "พักเปลี่ยนคาบ" else "คาบต่อไป")
                    views.setTextViewText(R.id.tv_countdown_text, "${formatDuration(minsUntil, false)} เริ่มเรียน")
                    views.setTextColor(R.id.tv_countdown_text, theme.accentColor)
                } else {
                    val badgeText = if (todayClasses.isNotEmpty()) "หมดคาบแล้ว" else "วันหยุด"
                    views.setTextViewText(R.id.tv_day_label, thaiDays[dayOfWeek])
                    views.setTextViewText(R.id.tv_status_badge, badgeText)
                    val nextDayPair = findNextSchoolDay(context, dayOfWeek)
                    val totalNext = nextDayPair?.second?.size ?: 0
                    views.setTextViewText(R.id.tv_time_range, if (totalNext > 0) "วันถัดไป $totalNext คาบ" else termLabel)
                    views.setTextViewText(R.id.tv_countdown_text, "ไม่มีเรียนแล้ว")
                    views.setTextColor(R.id.tv_countdown_text, theme.mutedTextColor)
                }

                val isFinishedForToday = (activeIndex == -1 && nextIndex == -1)

                if (todayClasses.size >= 3 && !isFinishedForToday) {
                    views.setViewVisibility(R.id.layout_mode_single, View.GONE)
                    views.setViewVisibility(R.id.layout_mode_split, View.GONE)
                    views.setViewVisibility(R.id.layout_mode_agenda, View.VISIBLE)

                    val rowIds = listOf(R.id.row_agenda_1, R.id.row_agenda_2, R.id.row_agenda_3)
                    val titleIds = listOf(R.id.tv_agenda_1_title, R.id.tv_agenda_2_title, R.id.tv_agenda_3_title)
                    val roomIds = listOf(R.id.tv_agenda_1_room, R.id.tv_agenda_2_room, R.id.tv_agenda_3_room)
                    val dotIds = listOf(R.id.tv_agenda_1_dot, R.id.tv_agenda_2_dot, R.id.tv_agenda_3_dot)
                    val timeIds = listOf(R.id.tv_agenda_1_time, R.id.tv_agenda_2_time, R.id.tv_agenda_3_time)

                    val focusIdx = if (activeIndex != -1) activeIndex else nextIndex

                    // Dynamic 3-row Spotlight Window:
                    // - If focusIdx == 0 (1st class): Row 1 = Class 1 (HERO), Row 2 = Class 2 (Medium), Row 3 = Class 3 (Faded)
                    // - If focusIdx > 0 (Middle or Last class): Row 1 = Previous Class (Small/Faded), Row 2 = Current Class (HERO), Row 3 = Next Class (or hidden if last class)
                    val slots: List<Int?> = if (focusIdx == 0) {
                        listOf(0, 1, 2)
                    } else {
                        val prevIdx = focusIdx - 1
                        val nextAfterIdx = if (focusIdx + 1 < todayClasses.size) focusIdx + 1 else null
                        listOf(prevIdx, focusIdx, nextAfterIdx)
                    }

                    for (row in 0 until 3) {
                        val itemIdx = slots[row]
                        if (itemIdx == null || itemIdx >= todayClasses.size) {
                            views.setViewVisibility(rowIds[row], View.GONE)
                            continue
                        }
                        views.setViewVisibility(rowIds[row], View.VISIBLE)

                        val item = todayClasses[itemIdx]
                        val isPast = currentMins >= item.endMinutes()
                        val isFocus = (itemIdx == focusIdx)
                        val isThirdFaded = (focusIdx == 0 && row == 2)

                        val marker = when {
                            isFocus -> "●"
                            isPast -> "✓"
                            else -> "○"
                        }
                        views.setTextViewText(titleIds[row], "$marker ${item.code} ${item.name}")
                        views.setTextViewText(roomIds[row], item.room)
                        views.setTextViewText(dotIds[row], "•")
                        views.setTextViewText(timeIds[row], item.shortRangeStr())

                        // Dynamic Font Sizing: Hero = 15.5sp, Normal = 12.5sp, Past/Faded = 11.5sp
                        val titleSp = when {
                            isFocus -> 15.5f
                            isPast || isThirdFaded -> 11.5f
                            else -> 12.5f
                        }
                        val metaSp = when {
                            isFocus -> 12.5f
                            isPast || isThirdFaded -> 11f
                            else -> 11.5f
                        }
                        views.setTextViewTextSize(titleIds[row], TypedValue.COMPLEX_UNIT_SP, titleSp)
                        views.setTextViewTextSize(roomIds[row], TypedValue.COMPLEX_UNIT_SP, metaSp)
                        views.setTextViewTextSize(dotIds[row], TypedValue.COMPLEX_UNIT_SP, metaSp)
                        views.setTextViewTextSize(timeIds[row], TypedValue.COMPLEX_UNIT_SP, metaSp)

                        val rowColor = when {
                            isFocus -> theme.accentColor
                            isPast || isThirdFaded -> theme.mutedTextColor
                            else -> theme.titleColor
                        }
                        val subColor = when {
                            isFocus -> theme.accentColor
                            isPast || isThirdFaded -> theme.mutedTextColor
                            else -> theme.subTextColor
                        }
                        views.setTextColor(titleIds[row], rowColor)
                        views.setTextColor(roomIds[row], subColor)
                        views.setTextColor(dotIds[row], subColor)
                        views.setTextColor(timeIds[row], subColor)
                    }
                } else if (todayClasses.size == 2 && !isFinishedForToday) {
                    views.setViewVisibility(R.id.layout_mode_single, View.GONE)
                    views.setViewVisibility(R.id.layout_mode_split, View.VISIBLE)
                    views.setViewVisibility(R.id.layout_mode_agenda, View.GONE)

                    val leftIdx = if (activeIndex != -1) activeIndex else nextIndex
                    val leftCls = todayClasses[leftIdx]

                    views.setTextViewText(R.id.tv_split_left_tag, if (activeIndex != -1) "กำลังเรียน" else "คาบถัดไป")
                    views.setTextColor(R.id.tv_split_left_tag, theme.accentColor)
                    views.setTextViewText(R.id.tv_split_left_title, "${leftCls.code} ${leftCls.name}")
                    views.setTextColor(R.id.tv_split_left_title, theme.titleColor)
                    views.setTextViewText(R.id.tv_split_left_sub, "${leftCls.room} • ${leftCls.shortRangeStr()} น.")
                    views.setTextColor(R.id.tv_split_left_sub, theme.subTextColor)

                    if (leftIdx + 1 < todayClasses.size) {
                        val rightCls = todayClasses[leftIdx + 1]
                        views.setTextViewText(R.id.tv_split_right_tag, "คาบต่อไป")
                        views.setTextViewText(R.id.tv_split_right_title, "${rightCls.code} ${rightCls.name}")
                        views.setTextViewText(R.id.tv_split_right_sub, "${rightCls.room} • ${rightCls.shortRangeStr()}")
                    } else {
                        val nextDayPair = findNextSchoolDay(context, dayOfWeek)
                        if (nextDayPair != null) {
                            val (daysAhead, nextList) = nextDayPair
                            val firstNext = nextList[0]
                            val targetDay = ((dayOfWeek - 1 + daysAhead) % 7) + 1
                            views.setTextViewText(R.id.tv_split_right_tag, if (daysAhead == 1) "พรุ่งนี้" else thaiDays[targetDay])
                            views.setTextViewText(R.id.tv_split_right_title, "${firstNext.code} ${firstNext.name}")
                            views.setTextViewText(R.id.tv_split_right_sub, "${firstNext.room} • ${firstNext.shortRangeStr()}")
                        }
                    }
                    views.setTextColor(R.id.tv_split_right_tag, theme.mutedTextColor)
                    views.setTextColor(R.id.tv_split_right_title, theme.subTextColor)
                    views.setTextColor(R.id.tv_split_right_sub, theme.mutedTextColor)
                } else {
                    views.setViewVisibility(R.id.layout_mode_single, View.VISIBLE)
                    views.setViewVisibility(R.id.layout_mode_split, View.GONE)
                    views.setViewVisibility(R.id.layout_mode_agenda, View.GONE)

                    views.setInt(R.id.hero_room_box, "setBackgroundResource", theme.badgeBgRes)
                    views.setTextColor(R.id.tv_subject_title, theme.titleColor)
                    views.setTextColor(R.id.tv_room_info, theme.subTextColor)
                    views.setTextColor(R.id.tv_hero_room_label, theme.mutedTextColor)
                    views.setTextColor(R.id.tv_hero_room_code, theme.accentColor)
                    views.setTextColor(R.id.tv_progress_bar_text, theme.accentColor)

                    val targetIdx = if (activeIndex != -1) activeIndex else nextIndex
                    if (targetIdx != -1) {
                        val cls = todayClasses[targetIdx]
                        views.setTextViewText(R.id.tv_subject_title, "${cls.code} ${cls.name}")
                        views.setTextViewText(R.id.tv_room_info, "เวลา ${cls.timeRangeStr()}")
                        views.setTextViewText(R.id.tv_hero_room_label, "ห้องเรียน")
                        views.setTextViewText(R.id.tv_hero_room_code, cls.room)

                        if (activeIndex != -1) {
                            val total = (cls.endMinutes() - cls.startMinutes()).coerceAtLeast(1)
                            val elapsed = (currentMins - cls.startMinutes()).coerceIn(0, total)
                            val pct = (elapsed * 100) / total
                            views.setTextViewText(R.id.tv_progress_bar_text, buildTextProgressBar(pct))
                        } else {
                            val minsUntil = cls.startMinutes() - currentMins
                            if (minsUntil <= 180) {
                                val pct = ((180 - minsUntil) * 100) / 180
                                views.setTextViewText(R.id.tv_progress_bar_text, "เตรียมเข้าเรียน  ${buildTextProgressBar(pct)}")
                            } else {
                                views.setTextViewText(R.id.tv_progress_bar_text, "ตารางเรียนรอบเช้า-บ่าย • 1 คาบ")
                            }
                        }
                    } else {
                        val nextDayPair = findNextSchoolDay(context, dayOfWeek)
                        if (nextDayPair != null) {
                            val (daysAhead, nextList) = nextDayPair
                            val firstCls = nextList[0]
                            val targetDay = ((dayOfWeek - 1 + daysAhead) % 7) + 1
                            val prefix = if (daysAhead == 1) "พรุ่งนี้" else thaiDays[targetDay]
                            views.setTextViewText(R.id.tv_subject_title, "$prefix: ${firstCls.code} ${firstCls.name}")
                            views.setTextViewText(R.id.tv_room_info, "เวลา ${firstCls.timeRangeStr()}")
                            views.setTextViewText(R.id.tv_hero_room_label, if (daysAhead == 1) "พรุ่งนี้" else "ห้องเรียน")
                            views.setTextViewText(R.id.tv_hero_room_code, firstCls.room)
                            views.setTextViewText(R.id.tv_progress_bar_text, "พักผ่อนตามอัธยาศัย")
                            views.setTextColor(R.id.tv_progress_bar_text, theme.mutedTextColor)
                        } else {
                            views.setTextViewText(R.id.tv_subject_title, "ยังไม่มีรายวิชาในตาราง")
                            views.setTextViewText(R.id.tv_room_info, "แตะวิดเจ็ตเพื่อเพิ่มวิชา")
                            views.setTextViewText(R.id.tv_hero_room_label, "สถานะ")
                            views.setTextViewText(R.id.tv_hero_room_code, "ว่าง")
                            views.setTextViewText(R.id.tv_progress_bar_text, "พร้อมจัดตารางเทอมใหม่")
                            views.setTextColor(R.id.tv_progress_bar_text, theme.mutedTextColor)
                        }
                    }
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
