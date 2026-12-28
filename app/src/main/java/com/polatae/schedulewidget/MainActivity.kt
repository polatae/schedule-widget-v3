package com.polatae.schedulewidget

import android.app.Activity
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import kotlin.concurrent.thread

class MainActivity : Activity() {

    companion object {
        private const val REQ_EXPORT_JSON = 1001
        private const val REQ_IMPORT_JSON = 1002
    }

    private var currentMode = "auto"
    private var currentAccent = "gold"
    private var currentOpacity = "solid"
    private var activeTab = "theme"
    private var lastMainTab = "theme"

    private var draftClasses: MutableList<ClassItem> = mutableListOf()
    private var draftTermLabel: String = "ภาค 2/2569"
    private var pendingChangeCount: Int = 0
    private var modifiedIds: MutableSet<String> = mutableSetOf()

    private var topSystemInsetPx: Int = 0
    private var bottomSystemInsetPx: Int = 0
    private var uiRefreshCallback: (() -> Unit)? = null

    private val dayCodes = listOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY,
        Calendar.SATURDAY,
        Calendar.SUNDAY
    )

    private fun isEn(): Boolean = AppSettings.isEnglish(this)

    private fun getShortDayLabel(dayCode: Int): String {
        return if (isEn()) {
            when (dayCode) {
                Calendar.MONDAY -> "Mon"
                Calendar.TUESDAY -> "Tue"
                Calendar.WEDNESDAY -> "Wed"
                Calendar.THURSDAY -> "Thu"
                Calendar.FRIDAY -> "Fri"
                Calendar.SATURDAY -> "Sat"
                Calendar.SUNDAY -> "Sun"
                else -> ""
            }
        } else {
            when (dayCode) {
                Calendar.MONDAY -> "จ."
                Calendar.TUESDAY -> "อ."
                Calendar.WEDNESDAY -> "พ."
                Calendar.THURSDAY -> "พฤ."
                Calendar.FRIDAY -> "ศ."
                Calendar.SATURDAY -> "ส."
                Calendar.SUNDAY -> "อา."
                else -> ""
            }
        }
    }

    private fun isSystemDark(): Boolean {
        val nightModeFlags = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun makePillDrawable(fillColor: Int, radiusDp: Int = 21, strokeColor: Int? = null, strokeWidthDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fillColor)
            if (strokeColor != null) {
                setStroke(dp(strokeWidthDp), strokeColor)
            }
        }
    }

    private fun makeCircleDrawable(fillColor: Int, strokeColor: Int? = null, strokeWidthDp: Int = 1): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            if (strokeColor != null) {
                setStroke(dp(strokeWidthDp), strokeColor)
            }
        }
    }

    private fun loadSavedIntoDraft() {
        draftClasses = ScheduleRepository.getAllClasses(this).toMutableList()
        draftTermLabel = ScheduleRepository.getTermLabel(this)
        pendingChangeCount = 0
        modifiedIds.clear()
    }

    private fun launchExportFilePicker() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "NowClass_Schedule_Backup.json")
        }
        startActivityForResult(intent, REQ_EXPORT_JSON)
    }

    private fun launchImportFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, REQ_IMPORT_JSON)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data ?: return

        if (requestCode == REQ_EXPORT_JSON) {
            try {
                val jsonText = ScheduleRepository.exportToJsonString(this)
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(
                    this,
                    if (isEn()) "Schedule exported successfully!" else "ส่งออกไฟล์ตารางเรียนเรียบร้อยแล้ว!",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    if (isEn()) "Failed to export file" else "ไม่สามารถบันทึกไฟล์ส่งออกได้",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else if (requestCode == REQ_IMPORT_JSON) {
            try {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val parsed = ScheduleRepository.parseImportJson(raw)
                if (parsed != null) {
                    val (importedTerm, importedList) = parsed
                    draftClasses = importedList.toMutableList()
                    draftTermLabel = importedTerm
                    modifiedIds = importedList.map { it.id }.toMutableSet()
                    pendingChangeCount = importedList.size.coerceAtLeast(1)
                    activeTab = "schedule"
                    lastMainTab = "schedule"

                    uiRefreshCallback?.invoke()
                    findViewById<ScrollView>(R.id.main_scroll_view).smoothScrollTo(0, 0)

                    Toast.makeText(
                        this,
                        if (isEn()) "Imported ${importedList.size} classes! Tap Save below to apply." else "นำเข้าสำเร็จ ${importedList.size} วิชา! กดบันทึกด้านล่างเพื่ออัปเดตวิดเจ็ต",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        if (isEn()) "Invalid NowClass JSON file" else "รูปแบบไฟล์ตารางเรียนไม่ถูกต้อง",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    if (isEn()) "Failed to read file" else "ไม่สามารถอ่านไฟล์ได้",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.isAppearanceLightStatusBars = !isSystemDark()
        insetsController.isAppearanceLightNavigationBars = !isSystemDark()

        setContentView(R.layout.activity_main)

        val rootView = findViewById<View>(android.R.id.content)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, windowInsets ->
            val sysBars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            topSystemInsetPx = sysBars.top
            bottomSystemInsetPx = sysBars.bottom
            uiRefreshCallback?.invoke()
            windowInsets
        }

        currentMode = ThemeHelper.getMode(this)
        currentAccent = ThemeHelper.getAccent(this)
        currentOpacity = ThemeHelper.getOpacity(this)
        loadSavedIntoDraft()

        val mainTabsRow = findViewById<LinearLayout>(R.id.main_tabs_row)
        val tabTheme = findViewById<TextView>(R.id.tab_theme)
        val tabSchedule = findViewById<TextView>(R.id.tab_schedule)
        val btnOpenSettings = findViewById<TextView>(R.id.btn_open_settings)
        val btnCloseSettings = findViewById<TextView>(R.id.btn_close_settings)

        val sectionTheme = findViewById<LinearLayout>(R.id.section_theme)
        val sectionSchedule = findViewById<LinearLayout>(R.id.section_schedule)
        val sectionSettings = findViewById<LinearLayout>(R.id.section_settings)

        val btnModeAuto = findViewById<TextView>(R.id.btn_mode_auto)
        val btnModeDark = findViewById<TextView>(R.id.btn_mode_dark)
        val btnModeLight = findViewById<TextView>(R.id.btn_mode_light)

        val btnOpSolid = findViewById<TextView>(R.id.btn_op_solid)
        val btnOpSemi = findViewById<TextView>(R.id.btn_op_semi)
        val btnOpGlass = findViewById<TextView>(R.id.btn_op_glass)

        val swatchGold = findViewById<View>(R.id.swatch_gold)
        val swatchBlue = findViewById<View>(R.id.swatch_blue)
        val swatchPurple = findViewById<View>(R.id.swatch_purple)
        val swatchGreen = findViewById<View>(R.id.swatch_green)
        val swatchPink = findViewById<View>(R.id.swatch_pink)

        val btnSave = findViewById<TextView>(R.id.btn_save)
        val tvColorName = findViewById<TextView>(R.id.tv_selected_color_name)

        val cardTermHeader = findViewById<LinearLayout>(R.id.card_term_header)
        val btnAddClass = findViewById<TextView>(R.id.btn_add_class)
        val btnEditTerm = findViewById<TextView>(R.id.btn_edit_term)
        val btnDiscardChanges = findViewById<TextView>(R.id.btn_discard_changes)
        val btnCommitSchedule = findViewById<TextView>(R.id.btn_commit_schedule)

        // Settings Cards & Controls
        val cardSetLang = findViewById<LinearLayout>(R.id.card_set_lang)
        val cardSetAccent = findViewById<LinearLayout>(R.id.card_set_accent)
        val cardSetBackup = findViewById<LinearLayout>(R.id.card_set_backup)
        val cardSetUpdate = findViewById<LinearLayout>(R.id.card_set_update)
        val cardSetAbout = findViewById<LinearLayout>(R.id.card_set_about)

        val btnLangTh = findViewById<TextView>(R.id.btn_lang_th)
        val btnLangEn = findViewById<TextView>(R.id.btn_lang_en)
        val appSwatchBlue = findViewById<View>(R.id.app_swatch_blue)
        val appSwatchGold = findViewById<View>(R.id.app_swatch_gold)
        val appSwatchPurple = findViewById<View>(R.id.app_swatch_purple)
        val appSwatchGreen = findViewById<View>(R.id.app_swatch_green)
        val appSwatchPink = findViewById<View>(R.id.app_swatch_pink)
        val tvAppAccentName = findViewById<TextView>(R.id.tv_app_accent_name)
        val btnExportJson = findViewById<TextView>(R.id.btn_export_json)
        val btnImportJson = findViewById<TextView>(R.id.btn_import_json)
        val btnUpdWifi = findViewById<TextView>(R.id.btn_upd_wifi)
        val btnUpdAny = findViewById<TextView>(R.id.btn_upd_any)
        val btnUpdOff = findViewById<TextView>(R.id.btn_upd_off)
        val btnCheckUpdateNow = findViewById<TextView>(R.id.btn_check_update_now)

        fun makeSwatchDrawable(fillHex: String, isSelected: Boolean, ringColor: Int): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(fillHex))
                if (isSelected) {
                    setStroke(dp(3), ringColor)
                } else {
                    setStroke(dp(1), Color.parseColor("#338E8E93"))
                }
            }
        }

        fun applyLocalizedLabels() {
            val en = isEn()
            findViewById<TextView>(R.id.tv_app_header_title).text = if (en) {
                if (activeTab == "settings") "Settings" else "NowClass"
            } else {
                if (activeTab == "settings") "ตั้งค่า" else "คาบนี้ (NowClass)"
            }
            tabTheme.text = if (en) "Widget Style" else "ตกแต่งวิดเจ็ต"
            tabSchedule.text = if (en) "Schedule" else "ตารางเรียน"
            btnCloseSettings.text = if (en) "← Back" else "← กลับหน้าหลัก"

            findViewById<TextView>(R.id.preview_badge).text = if (en) "Live Preview" else "พรีวิวสด"
            findViewById<TextView>(R.id.preview_room_label).text = if (en) "Room" else "ห้องเรียน"
            findViewById<TextView>(R.id.preview_note).text = if (en) "Live 4x2 home widget preview" else "ตัวอย่างหน้าตาจริงบนวิดเจ็ต 4x2"
            findViewById<TextView>(R.id.lbl_widget_bg_mode).text = if (en) "Widget Background Mode" else "โหมดสีพื้นหลังวิดเจ็ต"
            btnModeAuto.text = if (en) "Auto" else "อัตโนมัติ"
            btnModeDark.text = if (en) "Dark" else "โหมดมืด"
            btnModeLight.text = if (en) "Light" else "โหมดสว่าง"

            findViewById<TextView>(R.id.lbl_widget_palette).text = if (en) "Widget Accent Palette" else "จานสีไฮไลต์วิดเจ็ต"
            findViewById<TextView>(R.id.lbl_widget_opacity).text = if (en) "Widget Background Opacity" else "ความทึบพื้นหลังวิดเจ็ต"
            btnOpSolid.text = if (en) "Solid 92%" else "ทึบ 92%"
            btnOpSemi.text = if (en) "Semi 75%" else "โปร่ง 75%"
            btnOpGlass.text = if (en) "Glass 50%" else "ใส 50%"
            btnSave.text = if (en) "Save & Update Widget" else "บันทึกและอัปเดตวิดเจ็ต"

            btnEditTerm.text = if (en) "Edit" else "แก้ไข"
            btnAddClass.text = if (en) "+ Add New Class" else "+ เพิ่มรายวิชาใหม่"

            findViewById<TextView>(R.id.lbl_set_lang_title).text = if (en) "App & Widget Language" else "ภาษาของแอปและวิดเจ็ต"
            findViewById<TextView>(R.id.lbl_set_lang_sub).text = if (en) "Switch language for both app menus and home widgets" else "สลับภาษาเมนูในแอปและข้อความบนวิดเจ็ตได้ทันที"
            findViewById<TextView>(R.id.lbl_set_accent_title).text = if (en) "App Accent Color" else "สีธีมหลักของแอป"
            findViewById<TextView>(R.id.lbl_set_accent_sub).text = if (en) "Customize buttons, tabs, and highlights across the app" else "เปลี่ยนสีปุ่มกด แท็บ และไฮไลต์ทั้งหมดในหน้าแอป"
            findViewById<TextView>(R.id.lbl_set_backup_title).text = if (en) "Backup & Restore (Import / Export)" else "สำรองและกู้คืนตารางเรียน (Import / Export)"
            findViewById<TextView>(R.id.lbl_set_backup_sub).text = if (en) "Export schedule as .json file or restore from backup" else "ส่งออกเป็นไฟล์ .json เพื่อสำรองข้อมูลหรือแชร์ให้เพื่อน"
            btnExportJson.text = if (en) "Export (.json)" else "ส่งออก (Export)"
            btnImportJson.text = if (en) "Import (.json)" else "นำเข้า (Import)"

            findViewById<TextView>(R.id.lbl_set_update_title).text = if (en) "Automatic Update Check" else "การตรวจหาอัปเดตอัตโนมัติ"
            findViewById<TextView>(R.id.lbl_set_update_sub).text = if (en) "Check GitHub Releases for newer APK versions" else "เช็กเวอร์ชันใหม่จาก GitHub Releases อัตโนมัติ"
            btnUpdWifi.text = if (en) "Wi-Fi Only" else "เฉพาะ Wi-Fi"
            btnUpdAny.text = if (en) "Any Network" else "ทุกเครือข่าย"
            btnUpdOff.text = if (en) "Off" else "ปิด"
            btnCheckUpdateNow.text = if (en) "Check for Updates Now" else "ตรวจสอบอัปเดตตอนนี้"

            findViewById<TextView>(R.id.lbl_set_about_title).text = "คาบนี้ • NowClass v1.0.2"
            findViewById<TextView>(R.id.lbl_set_about_sub).text = if (en) {
                "Next (v1.1.0): Pre-class Push Notifications with customizable multi-interval reminders."
            } else {
                "เวอร์ชันถัดไป (v1.1.0): ระบบแจ้งเตือน Push Notification ล่วงหน้าก่อนถึงคาบเรียน (เลือกเตือนหลายช่วงเวลาได้)"
            }

            btnDiscardChanges.text = if (en) "Discard All" else "ย้อนกลับทั้งหมด"
            btnCommitSchedule.text = if (en) "Save & Update Widget" else "บันทึกและอัปเดตวิดเจ็ต"
        }

        fun updateUnsavedBanner() {
            val cardUnsaved = findViewById<LinearLayout>(R.id.card_unsaved_changes)
            val tvUnsavedTitle = findViewById<TextView>(R.id.tv_unsaved_title)
            val tvUnsavedSub = findViewById<TextView>(R.id.tv_unsaved_sub)
            val scrollContent = findViewById<LinearLayout>(R.id.main_scroll_content)
            val appAccent = AppSettings.resolveAppAccentColor(this)

            val topPad = topSystemInsetPx + dp(14)
            val baseBottomPad = bottomSystemInsetPx + dp(28)

            if (pendingChangeCount > 0 && activeTab == "schedule") {
                val isDark = isSystemDark()
                val floatingBg = if (isDark) Color.parseColor("#F526231C") else Color.parseColor("#F7FFFBF0")
                val warnStroke = Color.parseColor("#F5D08A")
                val discardBg = if (isDark) Color.parseColor("#3A3A3C") else Color.parseColor("#E5E5EA")
                val discardFg = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")

                cardUnsaved.background = makePillDrawable(floatingBg, 24, warnStroke, 2)
                tvUnsavedTitle.text = if (isEn()) {
                    "Unsaved Changes ($pendingChangeCount items)"
                } else {
                    "มีการเปลี่ยนแปลงที่ยังไม่บันทึก ($pendingChangeCount รายการ)"
                }
                tvUnsavedTitle.setTextColor(if (isDark) Color.parseColor("#F5D08A") else Color.parseColor("#A16A0B"))
                tvUnsavedSub.text = if (isEn()) {
                    "Tap Save to apply changes to your home widgets"
                } else {
                    "กดบันทึกเพื่ออัปเดตตารางเรียนขึ้นวิดเจ็ตทันที"
                }
                tvUnsavedSub.setTextColor(if (isDark) Color.parseColor("#E5E5EA") else Color.parseColor("#3A3A3C"))

                btnDiscardChanges.background = makePillDrawable(discardBg, 18)
                btnDiscardChanges.setTextColor(discardFg)
                btnCommitSchedule.background = makePillDrawable(appAccent, 18)

                val lp = cardUnsaved.layoutParams as android.widget.RelativeLayout.LayoutParams
                lp.setMargins(dp(14), dp(14), dp(14), bottomSystemInsetPx + dp(14))
                cardUnsaved.layoutParams = lp

                cardUnsaved.visibility = View.VISIBLE
                scrollContent.setPadding(dp(20), topPad, dp(20), bottomSystemInsetPx + dp(148))
            } else {
                cardUnsaved.visibility = View.GONE
                scrollContent.setPadding(dp(20), topPad, dp(20), baseBottomPad)
            }
        }

        fun refreshHeaderAndPreview() {
            val en = isEn()
            val savedTerm = ScheduleRepository.getTermLabel(this)
            findViewById<TextView>(R.id.tv_app_header_sub).text = "v1.0.2"
            findViewById<TextView>(R.id.tv_current_term_display).text =
                if (draftTermLabel != savedTerm) "$draftTermLabel (${if (en) "Edited" else "แก้ไขแล้ว"})" else draftTermLabel

            val firstSavedClass = ScheduleRepository.getAllClasses(this)
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes() }))
                .firstOrNull()
            if (firstSavedClass != null) {
                val dayName = AppSettings.getDayName(firstSavedClass.dayOfWeek, en)
                val countOnDay = ScheduleRepository.getClassesForDay(this, firstSavedClass.dayOfWeek).size
                findViewById<TextView>(R.id.preview_day).text = dayName
                findViewById<TextView>(R.id.preview_title).text = "${firstSavedClass.code} ${firstSavedClass.name}"
                findViewById<TextView>(R.id.preview_sub).text = if (en) {
                    "Time ${firstSavedClass.timeRangeStr(true)}"
                } else {
                    "เวลา ${firstSavedClass.timeRangeStr(false)}"
                }
                findViewById<TextView>(R.id.preview_room_code).text = firstSavedClass.room
                findViewById<TextView>(R.id.preview_footer).text = if (en) {
                    "Today • $countOnDay classes"
                } else {
                    "วันนี้มีเรียน $countOnDay คาบ"
                }
            } else {
                findViewById<TextView>(R.id.preview_day).text = if (en) "Monday" else "วันจันทร์"
                findViewById<TextView>(R.id.preview_title).text = "CDM4215 สื่อกับผู้มีชื่อเสียง"
                findViewById<TextView>(R.id.preview_sub).text = if (en) "Time 11:30 - 13:20" else "เวลา 11:30 - 13:20 น."
                findViewById<TextView>(R.id.preview_room_code).text = "SKB502"
                findViewById<TextView>(R.id.preview_footer).text = savedTerm
            }
            findViewById<TextView>(R.id.preview_countdown).text = if (en) "Starts in 1h 30m" else "อีก 1 ชม. 30 น. เริ่มเรียน"
        }

        fun renderScheduleList() {
            val container = findViewById<LinearLayout>(R.id.container_schedule_list)
            container.removeAllViews()

            val en = isEn()
            val appAccent = AppSettings.resolveAppAccentColor(this)
            val subtleFill = Color.parseColor("#1A8E8E93")
            val modifiedFill = if (isSystemDark()) Color.parseColor("#232B3A") else Color.parseColor("#EBF3FE")
            val badgeFill = Color.parseColor("#288E8E93")

            var totalCount = 0
            for (dayCode in dayCodes) {
                val dayName = AppSettings.getDayName(dayCode, en)
                val classes = draftClasses
                    .filter { it.dayOfWeek == dayCode }
                    .sortedBy { it.startMinutes() }
                if (classes.isEmpty()) continue
                totalCount += classes.size

                val dayHeader = TextView(this).apply {
                    text = if (en) "$dayName (${classes.size} classes)" else "$dayName (${classes.size} คาบ)"
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setPadding(dp(4), dp(12), dp(4), dp(6))
                }
                container.addView(dayHeader)

                for (cls in classes) {
                    val isModified = modifiedIds.contains(cls.id)
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = if (isModified) {
                            makePillDrawable(modifiedFill, 20, appAccent)
                        } else {
                            makePillDrawable(subtleFill, 20)
                        }
                        setPadding(dp(16), dp(14), dp(14), dp(14))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            bottomMargin = dp(8)
                        }
                    }

                    val infoCol = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }

                    val titleTv = TextView(this).apply {
                        text = if (isModified) "● ${cls.code} ${cls.name}" else "${cls.code} ${cls.name}"
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                    }

                    val subTv = TextView(this).apply {
                        text = if (en) {
                            "Room ${cls.room}  •  ${cls.timeRangeStr(true)}"
                        } else {
                            "ห้อง ${cls.room}  •  ${cls.timeRangeStr(false)}"
                        }
                        textSize = 13f
                        alpha = 0.75f
                        setPadding(0, dp(3), 0, 0)
                    }

                    infoCol.addView(titleTv)
                    infoCol.addView(subTv)

                    val editBtn = TextView(this).apply {
                        text = if (en) "Edit" else "แก้ไข"
                        textSize = 12f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(appAccent)
                        background = makePillDrawable(badgeFill, 14)
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        setOnClickListener {
                            showOneUIClassEditorDialog(cls) { updatedItem ->
                                val idx = draftClasses.indexOfFirst { it.id == updatedItem.id }
                                if (idx != -1) {
                                    draftClasses[idx] = updatedItem
                                }
                                modifiedIds.add(updatedItem.id)
                                pendingChangeCount++
                                updateUnsavedBanner()
                                renderScheduleList()
                                refreshHeaderAndPreview()
                            }
                        }
                    }

                    val delBtn = TextView(this).apply {
                        text = if (en) "Delete" else "ลบ"
                        textSize = 12f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor("#FF453A"))
                        background = makePillDrawable(badgeFill, 14)
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply {
                            marginStart = dp(6)
                        }
                        setOnClickListener {
                            showCenterConfirmDialog(
                                title = if (en) "Remove Class" else "ลบรายวิชา",
                                message = if (en) {
                                    "Remove ${cls.code} ${cls.name} from your schedule?"
                                } else {
                                    "ต้องการนำ ${cls.code} ${cls.name} ออกจากตารางเรียนใช่ไหม?"
                                },
                                confirmText = if (en) "Remove" else "นำออก",
                                isDestructive = true
                            ) {
                                draftClasses.removeAll { it.id == cls.id }
                                modifiedIds.remove(cls.id)
                                pendingChangeCount++
                                updateUnsavedBanner()
                                renderScheduleList()
                                refreshHeaderAndPreview()
                            }
                        }
                    }

                    card.addView(infoCol)
                    card.addView(editBtn)
                    card.addView(delBtn)
                    container.addView(card)
                }
            }

            if (totalCount == 0) {
                val emptyCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    background = makePillDrawable(subtleFill, 24)
                    setPadding(dp(22), dp(28), dp(22), dp(26))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp(8)
                    }
                }

                val emptyTitle = TextView(this).apply {
                    text = if (en) "No Classes Scheduled Yet" else "ตอนนี้ยังไม่มีคาบเรียนในตาราง"
                    textSize = 18f
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                }

                val emptyDesc = TextView(this).apply {
                    text = if (en) {
                        "Tap '+ Add New Class' above to create your first subject, or import a backup schedule file (.json) right away."
                    } else {
                        "กดปุ่ม '+ เพิ่มรายวิชาใหม่' ด้านบนเพื่อสร้างวิชาแรก หรือนำเข้าไฟล์ตารางเรียนที่สำรองไว้ (.json) ได้ทันที"
                    }
                    textSize = 14f
                    alpha = 0.75f
                    gravity = Gravity.CENTER
                    setPadding(0, dp(8), 0, dp(18))
                }

                val emptyActionsRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    weightSum = 2f
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }

                val quickAddBtn = TextView(this).apply {
                    text = if (en) "+ Add Class" else "+ เพิ่มคาบเรียน"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    background = makePillDrawable(appAccent, 18)
                    layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                        marginEnd = dp(6)
                    }
                    setOnClickListener {
                        btnAddClass.performClick()
                    }
                }

                val quickImportBtn = TextView(this).apply {
                    text = if (en) "Import File" else "นำเข้าไฟล์ (Import)"
                    textSize = 14f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(appAccent)
                    gravity = Gravity.CENTER
                    background = makePillDrawable(badgeFill, 18, appAccent, 1)
                    layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
                        marginStart = dp(6)
                    }
                    setOnClickListener {
                        launchImportFilePicker()
                    }
                }

                emptyActionsRow.addView(quickAddBtn)
                emptyActionsRow.addView(quickImportBtn)

                emptyCard.addView(emptyTitle)
                emptyCard.addView(emptyDesc)
                emptyCard.addView(emptyActionsRow)
                container.addView(emptyCard)
            }
        }

        fun refreshUI() {
            ThemeHelper.savePrefs(this, currentMode, currentAccent, currentOpacity)
            applyLocalizedLabels()

            val colors = ThemeHelper.resolveColors(this)
            val appAccent = AppSettings.resolveAppAccentColor(this)
            val subtleCardFill = Color.parseColor("#1A8E8E93")
            val inactivePillFill = Color.parseColor("#248E8E93")
            val en = isEn()
            val isSettingsOpen = (activeTab == "settings")

            btnOpenSettings.background = makeCircleDrawable(
                if (isSettingsOpen) appAccent else inactivePillFill
            )
            btnOpenSettings.setTextColor(if (isSettingsOpen) Color.WHITE else Color.parseColor("#8E8E93"))

            mainTabsRow.visibility = if (isSettingsOpen) View.GONE else View.VISIBLE

            tabTheme.background = makePillDrawable(if (activeTab == "theme") appAccent else inactivePillFill, 21)
            tabTheme.setTextColor(if (activeTab == "theme") Color.WHITE else Color.parseColor("#8E8E93"))

            tabSchedule.background = makePillDrawable(if (activeTab == "schedule") appAccent else inactivePillFill, 21)
            tabSchedule.setTextColor(if (activeTab == "schedule") Color.WHITE else Color.parseColor("#8E8E93"))

            btnCloseSettings.background = makePillDrawable(inactivePillFill, 19)
            btnCloseSettings.setTextColor(appAccent)

            sectionTheme.visibility = if (activeTab == "theme") View.VISIBLE else View.GONE
            sectionSchedule.visibility = if (activeTab == "schedule") View.VISIBLE else View.GONE
            sectionSettings.visibility = if (activeTab == "settings") View.VISIBLE else View.GONE

            // Authentic 4x2 Widget Preview Card Styling
            val previewCard = findViewById<LinearLayout>(R.id.preview_card)
            previewCard.background = makePillDrawable(colors.bgColor, 24)

            findViewById<TextView>(R.id.preview_day).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_title).setTextColor(colors.titleColor)
            findViewById<TextView>(R.id.preview_sub).setTextColor(colors.subTextColor)
            findViewById<TextView>(R.id.preview_note).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_footer).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_countdown).setTextColor(colors.accentColor)

            val badge = findViewById<TextView>(R.id.preview_badge)
            badge.setBackgroundResource(colors.badgeBgRes)
            badge.setTextColor(colors.badgeTextColor)

            val roomBox = findViewById<LinearLayout>(R.id.preview_room_box)
            roomBox.setBackgroundResource(colors.badgeBgRes)
            findViewById<TextView>(R.id.preview_room_label).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_room_code).setTextColor(colors.accentColor)

            for ((key, btn) in listOf("auto" to btnModeAuto, "dark" to btnModeDark, "light" to btnModeLight)) {
                val selected = (key == currentMode)
                btn.background = makePillDrawable(if (selected) appAccent else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            for ((key, btn) in listOf("solid" to btnOpSolid, "semi" to btnOpSemi, "glass" to btnOpGlass)) {
                val selected = (key == currentOpacity)
                btn.background = makePillDrawable(if (selected) appAccent else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            swatchGold.background = makeSwatchDrawable("#F5D08A", currentAccent == "gold", appAccent)
            swatchBlue.background = makeSwatchDrawable("#64A8FF", currentAccent == "blue", appAccent)
            swatchPurple.background = makeSwatchDrawable("#C4B5FD", currentAccent == "purple", appAccent)
            swatchGreen.background = makeSwatchDrawable("#6EE7B7", currentAccent == "green", appAccent)
            swatchPink.background = makeSwatchDrawable("#F9A8D4", currentAccent == "pink", appAccent)

            tvColorName.text = when (currentAccent) {
                "blue" -> if (en) "One UI Blue" else "ฟ้า One UI"
                "purple" -> if (en) "Pastel Purple" else "ม่วงพาสเทล"
                "green" -> if (en) "Mint Green" else "เขียวมิ้นต์"
                "pink" -> if (en) "Rose Pink" else "ชมพูโรส"
                else -> if (en) "Warm Cream" else "ครีมอุ่น"
            }

            btnSave.background = makePillDrawable(appAccent, 26)

            // Apply Rounded Card Backgrounds to Term Header & All Settings Cards (22dp radius)
            cardTermHeader.background = makePillDrawable(subtleCardFill, 22)
            btnAddClass.background = makePillDrawable(appAccent, 25)
            btnEditTerm.background = makePillDrawable(inactivePillFill, 18)
            btnEditTerm.setTextColor(appAccent)

            cardSetLang.background = makePillDrawable(subtleCardFill, 22)
            cardSetAccent.background = makePillDrawable(subtleCardFill, 22)
            cardSetBackup.background = makePillDrawable(subtleCardFill, 22)
            cardSetUpdate.background = makePillDrawable(subtleCardFill, 22)
            cardSetAbout.background = makePillDrawable(subtleCardFill, 22)

            // Settings Tab Visuals
            btnLangTh.background = makePillDrawable(if (!en) appAccent else inactivePillFill, 18)
            btnLangTh.setTextColor(if (!en) Color.WHITE else Color.parseColor("#8E8E93"))
            btnLangEn.background = makePillDrawable(if (en) appAccent else inactivePillFill, 18)
            btnLangEn.setTextColor(if (en) Color.WHITE else Color.parseColor("#8E8E93"))

            val selAppAccent = AppSettings.getAppAccent(this)
            appSwatchBlue.background = makeSwatchDrawable("#2B7DE9", selAppAccent == "blue", appAccent)
            appSwatchGold.background = makeSwatchDrawable("#D49B35", selAppAccent == "gold", appAccent)
            appSwatchPurple.background = makeSwatchDrawable("#8B5CF6", selAppAccent == "purple", appAccent)
            appSwatchGreen.background = makeSwatchDrawable("#10B981", selAppAccent == "green", appAccent)
            appSwatchPink.background = makeSwatchDrawable("#EC4899", selAppAccent == "pink", appAccent)

            tvAppAccentName.text = when (selAppAccent) {
                "gold" -> if (en) "Warm Amber" else "ทองอำพัน"
                "purple" -> if (en) "Royal Purple" else "ม่วงไวโอเล็ต"
                "green" -> if (en) "Emerald Mint" else "เขียวมรกต"
                "pink" -> if (en) "Rose Pink" else "ชมพูโรส"
                else -> if (en) "One UI Blue" else "ฟ้า One UI"
            }

            btnExportJson.background = makePillDrawable(appAccent, 18)
            btnImportJson.background = makePillDrawable(inactivePillFill, 18, appAccent, 1)
            btnImportJson.setTextColor(appAccent)

            val autoUpd = AppSettings.isAutoUpdateEnabled(this)
            val wifiOnly = AppSettings.isWifiOnlyUpdate(this)

            btnUpdWifi.background = makePillDrawable(if (autoUpd && wifiOnly) appAccent else inactivePillFill, 16)
            btnUpdWifi.setTextColor(if (autoUpd && wifiOnly) Color.WHITE else Color.parseColor("#8E8E93"))

            btnUpdAny.background = makePillDrawable(if (autoUpd && !wifiOnly) appAccent else inactivePillFill, 16)
            btnUpdAny.setTextColor(if (autoUpd && !wifiOnly) Color.WHITE else Color.parseColor("#8E8E93"))

            btnUpdOff.background = makePillDrawable(if (!autoUpd) appAccent else inactivePillFill, 16)
            btnUpdOff.setTextColor(if (!autoUpd) Color.WHITE else Color.parseColor("#8E8E93"))

            btnCheckUpdateNow.background = makePillDrawable(inactivePillFill, 18)
            btnCheckUpdateNow.setTextColor(appAccent)

            refreshHeaderAndPreview()
            updateUnsavedBanner()
            if (activeTab == "schedule") {
                renderScheduleList()
            }
        }

        uiRefreshCallback = { refreshUI() }

        fun commitAllStagedChanges() {
            ScheduleRepository.commitBatchChanges(this, draftClasses, draftTermLabel)
            loadSavedIntoDraft()
            updateUnsavedBanner()
            renderScheduleList()
            refreshHeaderAndPreview()
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(
                this,
                if (isEn()) "Schedule saved & widgets updated!" else "บันทึกตารางเรียนและอัปเดตวิดเจ็ตเรียบร้อย!",
                Toast.LENGTH_SHORT
            ).show()
        }

        fun switchTabWithGuard(targetTab: String) {
            if (activeTab == "schedule" && targetTab != "schedule" && pendingChangeCount > 0) {
                showUnsavedGuardDialog(
                    onSaveNow = {
                        commitAllStagedChanges()
                        if (targetTab != "settings") lastMainTab = targetTab
                        activeTab = targetTab
                        refreshUI()
                    },
                    onDiscard = {
                        loadSavedIntoDraft()
                        if (targetTab != "settings") lastMainTab = targetTab
                        activeTab = targetTab
                        refreshUI()
                    }
                )
            } else {
                if (targetTab != "settings") lastMainTab = targetTab
                activeTab = targetTab
                refreshUI()
            }
        }

        tabTheme.setOnClickListener { switchTabWithGuard("theme") }
        tabSchedule.setOnClickListener { switchTabWithGuard("schedule") }

        btnOpenSettings.setOnClickListener {
            if (activeTab == "settings") {
                activeTab = lastMainTab
                refreshUI()
            } else {
                switchTabWithGuard("settings")
            }
        }

        btnCloseSettings.setOnClickListener {
            activeTab = lastMainTab
            refreshUI()
        }

        btnModeAuto.setOnClickListener { currentMode = "auto"; refreshUI() }
        btnModeDark.setOnClickListener { currentMode = "dark"; refreshUI() }
        btnModeLight.setOnClickListener { currentMode = "light"; refreshUI() }

        btnOpSolid.setOnClickListener { currentOpacity = "solid"; refreshUI() }
        btnOpSemi.setOnClickListener { currentOpacity = "semi"; refreshUI() }
        btnOpGlass.setOnClickListener { currentOpacity = "glass"; refreshUI() }

        swatchGold.setOnClickListener { currentAccent = "gold"; refreshUI() }
        swatchBlue.setOnClickListener { currentAccent = "blue"; refreshUI() }
        swatchPurple.setOnClickListener { currentAccent = "purple"; refreshUI() }
        swatchGreen.setOnClickListener { currentAccent = "green"; refreshUI() }
        swatchPink.setOnClickListener { currentAccent = "pink"; refreshUI() }

        btnSave.setOnClickListener {
            refreshUI()
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(
                this,
                if (isEn()) "Widget theme saved & updated!" else "บันทึกธีมและอัปเดตวิดเจ็ตเรียบร้อย!",
                Toast.LENGTH_SHORT
            ).show()
        }

        btnAddClass.setOnClickListener {
            showOneUIClassEditorDialog(null) { newItem ->
                draftClasses.add(newItem)
                modifiedIds.add(newItem.id)
                pendingChangeCount++
                updateUnsavedBanner()
                renderScheduleList()
                refreshHeaderAndPreview()
            }
        }

        btnEditTerm.setOnClickListener {
            showOneUITermEditorDialog(draftTermLabel) { newTerm ->
                if (newTerm != draftTermLabel) {
                    draftTermLabel = newTerm
                    pendingChangeCount++
                    updateUnsavedBanner()
                    refreshHeaderAndPreview()
                }
            }
        }

        btnCommitSchedule.setOnClickListener {
            commitAllStagedChanges()
        }

        btnDiscardChanges.setOnClickListener {
            showCenterConfirmDialog(
                title = if (isEn()) "Discard All Changes" else "ย้อนกลับทั้งหมด",
                message = if (isEn()) {
                    "Discard all $pendingChangeCount pending changes and revert to your last saved schedule?"
                } else {
                    "ต้องการยกเลิกการเปลี่ยนแปลงทั้ง $pendingChangeCount รายการ และกลับไปใช้ข้อมูลล่าสุดที่บันทึกไว้ใช่ไหม?"
                },
                confirmText = if (isEn()) "Discard" else "ย้อนกลับ",
                isDestructive = true
            ) {
                loadSavedIntoDraft()
                updateUnsavedBanner()
                renderScheduleList()
                refreshHeaderAndPreview()
                Toast.makeText(
                    this,
                    if (isEn()) "Reverted to saved schedule" else "ย้อนกลับเป็นตารางเดิมแล้ว",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // Settings Listeners
        btnLangTh.setOnClickListener {
            AppSettings.setLanguage(this, "th")
            refreshUI()
            ScheduleWidgetProvider.updateAllWidgets(this)
        }
        btnLangEn.setOnClickListener {
            AppSettings.setLanguage(this, "en")
            refreshUI()
            ScheduleWidgetProvider.updateAllWidgets(this)
        }

        appSwatchBlue.setOnClickListener { AppSettings.setAppAccent(this, "blue"); refreshUI() }
        appSwatchGold.setOnClickListener { AppSettings.setAppAccent(this, "gold"); refreshUI() }
        appSwatchPurple.setOnClickListener { AppSettings.setAppAccent(this, "purple"); refreshUI() }
        appSwatchGreen.setOnClickListener { AppSettings.setAppAccent(this, "green"); refreshUI() }
        appSwatchPink.setOnClickListener { AppSettings.setAppAccent(this, "pink"); refreshUI() }

        btnExportJson.setOnClickListener { launchExportFilePicker() }
        btnImportJson.setOnClickListener { launchImportFilePicker() }

        btnUpdWifi.setOnClickListener {
            AppSettings.setAutoUpdateEnabled(this, true)
            AppSettings.setWifiOnlyUpdate(this, true)
            refreshUI()
        }
        btnUpdAny.setOnClickListener {
            AppSettings.setAutoUpdateEnabled(this, true)
            AppSettings.setWifiOnlyUpdate(this, false)
            refreshUI()
        }
        btnUpdOff.setOnClickListener {
            AppSettings.setAutoUpdateEnabled(this, false)
            refreshUI()
        }

        btnCheckUpdateNow.setOnClickListener {
            Toast.makeText(
                this,
                if (isEn()) "Checking GitHub Releases..." else "กำลังตรวจสอบเวอร์ชันล่าสุด...",
                Toast.LENGTH_SHORT
            ).show()
            checkGitHubReleaseUpdate(manualTrigger = true)
        }

        refreshUI()
        checkGitHubReleaseUpdate(manualTrigger = false)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (activeTab == "settings") {
            activeTab = lastMainTab
            uiRefreshCallback?.invoke()
            return
        }
        if (pendingChangeCount > 0) {
            showUnsavedGuardDialog(
                onSaveNow = {
                    ScheduleRepository.commitBatchChanges(this, draftClasses, draftTermLabel)
                    ScheduleWidgetProvider.updateAllWidgets(this)
                    Toast.makeText(
                        this,
                        if (isEn()) "Saved & updated!" else "บันทึกและอัปเดตวิดเจ็ตเรียบร้อย!",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                },
                onDiscard = {
                    finish()
                }
            )
        } else {
            super.onBackPressed()
        }
    }

    private fun showUnsavedGuardDialog(onSaveNow: () -> Unit, onDiscard: () -> Unit) {
        val en = isEn()
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val msgColor = if (isDark) Color.parseColor("#D1D1D6") else Color.parseColor("#3A3A3C")
        val (dialog, card) = createStyledDialog(Gravity.CENTER)

        val tvTitle = TextView(this).apply {
            text = if (en) "Unsaved Schedule Changes" else "คุณยังไม่ได้กดบันทึกตารางเรียน"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        val tvMsg = TextView(this).apply {
            text = if (en) {
                "You have $pendingChangeCount unsaved changes. Save and update your widgets before leaving?"
            } else {
                "คุณมีการเปลี่ยนแปลงทั้งหมด $pendingChangeCount รายการ ต้องการบันทึกและอัปเดตวิดเจ็ตก่อนออกจากหน้านี้ใช่ไหม?"
            }
            textSize = 15f
            setTextColor(msgColor)
            setPadding(0, dp(10), 0, dp(6))
        }
        card.addView(tvTitle)
        card.addView(tvMsg)

        val actions = buildDialogActionRow(
            cancelText = if (en) "Discard" else "ละทิ้ง (ย้อนกลับ)",
            confirmText = if (en) "Save Now" else "บันทึกเลย",
            isDestructive = false,
            isDark = isDark,
            onCancel = {
                dialog.dismiss()
                onDiscard()
            },
            onConfirm = {
                dialog.dismiss()
                onSaveNow()
            }
        )
        card.addView(actions)
        dialog.show()
    }

    private fun createStyledDialog(gravity: Int = Gravity.BOTTOM): Pair<Dialog, LinearLayout> {
        val isDark = isSystemDark()
        val sheetBg = if (isDark) Color.parseColor("#1C1C1E") else Color.parseColor("#FFFFFF")

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val outerWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val horizPad = if (gravity == Gravity.CENTER) dp(24) else dp(16)
            setPadding(horizPad, dp(16), horizPad, dp(16))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makePillDrawable(sheetBg, 28)
            setPadding(dp(22), dp(22), dp(22), dp(20))
        }

        outerWrapper.addView(card)
        dialog.setContentView(outerWrapper)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(gravity)
        }
        return Pair(dialog, card)
    }

    private fun buildLabeledInputBox(
        label: String,
        hintText: String,
        initialValue: String,
        isDark: Boolean
    ): Pair<LinearLayout, EditText> {
        val labelColor = if (isDark) Color.parseColor("#AEAEB2") else Color.parseColor("#636366")
        val inputBg = if (isDark) Color.parseColor("#2C2C2E") else Color.parseColor("#F2F2F7")
        val textColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val hintColor = if (isDark) Color.parseColor("#636366") else Color.parseColor("#AEAEB2")

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
            }
        }

        val tvLabel = TextView(this).apply {
            text = label
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(labelColor)
            setPadding(dp(4), 0, 0, dp(6))
        }

        val editText = EditText(this).apply {
            setText(initialValue)
            hint = hintText
            textSize = 15f
            setTextColor(textColor)
            setHintTextColor(hintColor)
            background = makePillDrawable(inputBg, 16)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT
        }

        wrapper.addView(tvLabel)
        wrapper.addView(editText)
        return Pair(wrapper, editText)
    }

    private fun buildDialogActionRow(
        cancelText: String,
        confirmText: String,
        isDestructive: Boolean,
        isDark: Boolean,
        onCancel: () -> Unit,
        onConfirm: () -> Unit
    ): LinearLayout {
        val cancelBg = if (isDark) Color.parseColor("#2C2C2E") else Color.parseColor("#E5E5EA")
        val cancelFg = if (isDark) Color.parseColor("#E5E5EA") else Color.parseColor("#3A3A3C")
        val confirmBg = if (isDestructive) Color.parseColor("#FF453A") else AppSettings.resolveAppAccentColor(this)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(20)
            }
        }

        val btnCancel = TextView(this).apply {
            text = cancelText
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(cancelFg)
            gravity = Gravity.CENTER
            background = makePillDrawable(cancelBg, 22)
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { onCancel() }
        }

        val btnConfirm = TextView(this).apply {
            text = confirmText
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = makePillDrawable(confirmBg, 22)
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply {
                marginStart = dp(6)
            }
            setOnClickListener { onConfirm() }
        }

        row.addView(btnCancel)
        row.addView(btnConfirm)
        return row
    }

    private fun showOneUIClassEditorDialog(existing: ClassItem?, onDone: (ClassItem) -> Unit) {
        val en = isEn()
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val labelColor = if (isDark) Color.parseColor("#AEAEB2") else Color.parseColor("#636366")
        val pillUnselectedBg = if (isDark) Color.parseColor("#2C2C2E") else Color.parseColor("#F2F2F7")
        val pillSelectedBg = AppSettings.resolveAppAccentColor(this)

        val (dialog, card) = createStyledDialog(Gravity.BOTTOM)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val tvTitle = TextView(this).apply {
            text = if (existing == null) (if (en) "Add New Class" else "เพิ่มรายวิชาใหม่") else (if (en) "Edit Class" else "แก้ไขรายวิชา")
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        content.addView(tvTitle)

        var selectedDay = existing?.dayOfWeek ?: Calendar.MONDAY
        val tvDayHeader = TextView(this).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(pillSelectedBg)
            setPadding(dp(4), dp(14), 0, dp(8))
        }
        content.addView(tvDayHeader)

        val dayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 7f
        }
        val dayButtons = mutableListOf<Pair<Int, TextView>>()

        fun refreshDayPills() {
            val fullDay = AppSettings.getDayName(selectedDay, en)
            tvDayHeader.text = if (en) "Day • Selected: $fullDay" else "วันเรียน • เลือกอยู่: $fullDay"
            for ((code, btn) in dayButtons) {
                val active = (code == selectedDay)
                btn.background = makePillDrawable(if (active) pillSelectedBg else pillUnselectedBg, 14)
                btn.setTextColor(if (active) Color.WHITE else labelColor)
            }
        }

        for (dayCode in dayCodes) {
            val btn = TextView(this).apply {
                text = getShortDayLabel(dayCode)
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                }
                setOnClickListener {
                    selectedDay = dayCode
                    refreshDayPills()
                }
            }
            dayButtons.add(dayCode to btn)
            dayRow.addView(btn)
        }
        refreshDayPills()
        content.addView(dayRow)

        val (codeBox, etCode) = buildLabeledInputBox(
            if (en) "Subject Code" else "รหัสวิชา",
            if (en) "e.g. CDM2403" else "เช่น CDM2403",
            existing?.code ?: "",
            isDark
        )
        val (nameBox, etName) = buildLabeledInputBox(
            if (en) "Subject Name" else "ชื่อวิชา",
            if (en) "e.g. Relationship Management" else "เช่น การสื่อสารเพื่อจัดการความสัมพันธ์",
            existing?.name ?: "",
            isDark
        )
        val (roomBox, etRoom) = buildLabeledInputBox(
            if (en) "Room / Building" else "ห้องเรียน / ตึกเรียน",
            if (en) "e.g. SKB502" else "เช่น SKB502",
            existing?.room ?: "",
            isDark
        )

        content.addView(codeBox)
        content.addView(nameBox)
        content.addView(roomBox)

        var startH = existing?.startHour ?: 9
        var startM = existing?.startMin ?: 30
        var endH = existing?.endHour ?: 11
        var endM = existing?.endMin ?: 20

        val timeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(14)
            }
        }

        val leftTimeCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makePillDrawable(pillUnselectedBg, 16)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        }
        val tvStartHeader = TextView(this).apply {
            text = if (en) "Start Time" else "เวลาเริ่มเรียน"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(labelColor)
        }
        val tvStartValue = TextView(this).apply {
            text = String.format("%02d:%02d", startH, startM) + if (en) "" else " น."
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(pillSelectedBg)
            setPadding(0, dp(4), 0, 0)
        }
        leftTimeCard.addView(tvStartHeader)
        leftTimeCard.addView(tvStartValue)
        leftTimeCard.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                startH = h
                startM = m
                tvStartValue.text = String.format("%02d:%02d", startH, startM) + if (en) "" else " น."
            }, startH, startM, true).show()
        }

        val rightTimeCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = makePillDrawable(pillUnselectedBg, 16)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        }
        val tvEndHeader = TextView(this).apply {
            text = if (en) "End Time" else "เวลาเลิกเรียน"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(labelColor)
        }
        val tvEndValue = TextView(this).apply {
            text = String.format("%02d:%02d", endH, endM) + if (en) "" else " น."
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(pillSelectedBg)
            setPadding(0, dp(4), 0, 0)
        }
        rightTimeCard.addView(tvEndHeader)
        rightTimeCard.addView(tvEndValue)
        rightTimeCard.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                endH = h
                endM = m
                tvEndValue.text = String.format("%02d:%02d", endH, endM) + if (en) "" else " น."
            }, endH, endM, true).show()
        }

        timeRow.addView(leftTimeCard)
        timeRow.addView(rightTimeCard)
        content.addView(timeRow)

        val actions = buildDialogActionRow(
            cancelText = if (en) "Cancel" else "ยกเลิก",
            confirmText = if (en) "Done" else "ตกลง",
            isDestructive = false,
            isDark = isDark,
            onCancel = { dialog.dismiss() },
            onConfirm = {
                val code = etCode.text.toString().trim().ifEmpty { "SUBJ" }
                val name = etName.text.toString().trim().ifEmpty { if (en) "New Subject" else "รายวิชาใหม่" }
                val room = etRoom.text.toString().trim().ifEmpty { "-" }

                val item = ClassItem(
                    id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                    dayOfWeek = selectedDay,
                    code = code,
                    name = name,
                    room = room,
                    startHour = startH,
                    startMin = startM,
                    endHour = endH,
                    endMin = endM
                )
                dialog.dismiss()
                onDone(item)
            }
        )
        content.addView(actions)

        scroll.addView(content)
        card.addView(scroll)
        dialog.show()
    }

    private fun showOneUITermEditorDialog(currentTerm: String, onDone: (String) -> Unit) {
        val en = isEn()
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val (dialog, card) = createStyledDialog(Gravity.BOTTOM)

        val tvTitle = TextView(this).apply {
            text = if (en) "Edit Semester Label" else "แก้ไขชื่อภาคการศึกษา"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        card.addView(tvTitle)

        val (termBox, etTerm) = buildLabeledInputBox(
            label = if (en) "Semester Label" else "ชื่อภาคการศึกษา",
            hintText = if (en) "e.g. Term 1/2027" else "เช่น ภาค 1/2570",
            initialValue = currentTerm,
            isDark = isDark
        )
        card.addView(termBox)

        val actions = buildDialogActionRow(
            cancelText = if (en) "Cancel" else "ยกเลิก",
            confirmText = if (en) "Done" else "ตกลง",
            isDestructive = false,
            isDark = isDark,
            onCancel = { dialog.dismiss() },
            onConfirm = {
                val updated = etTerm.text.toString().trim().ifEmpty { "NowClass" }
                dialog.dismiss()
                onDone(updated)
            }
        )
        card.addView(actions)
        dialog.show()
    }

    private fun showCenterConfirmDialog(
        title: String,
        message: String,
        confirmText: String,
        isDestructive: Boolean,
        onConfirmed: () -> Unit
    ) {
        val en = isEn()
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val msgColor = if (isDark) Color.parseColor("#D1D1D6") else Color.parseColor("#3A3A3C")
        val (dialog, card) = createStyledDialog(Gravity.CENTER)

        val tvTitle = TextView(this).apply {
            text = title
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        val tvMsg = TextView(this).apply {
            text = message
            textSize = 15f
            setTextColor(msgColor)
            setPadding(0, dp(10), 0, dp(4))
        }
        card.addView(tvTitle)
        card.addView(tvMsg)

        val actions = buildDialogActionRow(
            cancelText = if (en) "Cancel" else "ยกเลิก",
            confirmText = confirmText,
            isDestructive = isDestructive,
            isDark = isDark,
            onCancel = { dialog.dismiss() },
            onConfirm = {
                dialog.dismiss()
                onConfirmed()
            }
        )
        card.addView(actions)
        dialog.show()
    }

    private fun isWifiConnected(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (_: Exception) {
            false
        }
    }

    private fun parseSemVer(versionStr: String): List<Int> {
        return versionStr.removePrefix("v")
            .split(".")
            .map { it.trim().toIntOrNull() ?: 0 }
    }

    private fun isVersionNewer(remoteVer: String, localVer: String): Boolean {
        val r = parseSemVer(remoteVer)
        val l = parseSemVer(localVer)
        val maxLen = maxOf(r.size, l.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv > lv) return true
            if (rv < lv) return false
        }
        return false
    }

    private fun checkGitHubReleaseUpdate(manualTrigger: Boolean) {
        if (!manualTrigger) {
            if (!AppSettings.isAutoUpdateEnabled(this)) return
            if (AppSettings.isWifiOnlyUpdate(this) && !isWifiConnected()) return
        }

        val appAccent = AppSettings.resolveAppAccentColor(this)
        val en = isEn()

        thread {
            try {
                val url = URL("https://api.github.com/repos/polatae/schedule-widget-v3/releases/latest")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val json = JSONObject(body)
                    val tagName = json.optString("tag_name", "")
                    val currentVerName = packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0.2"

                    if (isVersionNewer(tagName, currentVerName)) {
                        var apkDownloadUrl = json.optString("html_url", "https://github.com/polatae/schedule-widget-v3/releases/latest")
                        val assets = json.optJSONArray("assets")
                        if (assets != null && assets.length() > 0) {
                            for (i in 0 until assets.length()) {
                                val asset = assets.getJSONObject(i)
                                val browserUrl = asset.optString("browser_download_url", "")
                                if (browserUrl.endsWith(".apk")) {
                                    apkDownloadUrl = browserUrl
                                    break
                                }
                            }
                        }

                        runOnUiThread {
                            val banner = findViewById<LinearLayout>(R.id.banner_update)
                            val tvTitle = findViewById<TextView>(R.id.tv_update_title)
                            val tvSub = findViewById<TextView>(R.id.tv_update_sub)
                            val btnDownload = findViewById<TextView>(R.id.btn_download_update)

                            banner.background = makePillDrawable(Color.parseColor("#262B7DE9"), 20)
                            tvTitle.text = if (en) "New Version ($tagName) Available!" else "พบเวอร์ชันใหม่ ($tagName) บน GitHub!"
                            tvTitle.setTextColor(appAccent)
                            tvSub.text = if (en) "Tap to download the latest APK" else "แตะเพื่อดาวน์โหลดไฟล์ APK ล่าสุด"
                            btnDownload.text = if (en) "Update" else "อัปเดต"
                            btnDownload.background = makePillDrawable(appAccent, 18)
                            btnDownload.setOnClickListener {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkDownloadUrl)))
                            }
                            banner.visibility = View.VISIBLE
                        }
                    } else if (manualTrigger) {
                        runOnUiThread {
                            Toast.makeText(
                                this,
                                if (en) "You're already on the latest version (v$currentVerName)" else "คุณใช้งานเวอร์ชันล่าสุดอยู่แล้ว (v$currentVerName)",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            } catch (_: Exception) {
                if (manualTrigger) {
                    runOnUiThread {
                        Toast.makeText(
                            this,
                            if (en) "Unable to reach GitHub right now" else "ไม่สามารถเชื่อมต่อเพื่อเช็กอัปเดตได้ในขณะนี้",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }
}
