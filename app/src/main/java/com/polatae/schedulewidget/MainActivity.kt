package com.polatae.schedulewidget

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private var currentMode = "auto"
    private var currentAccent = "gold"
    private var currentOpacity = "solid"
    private var activeTab = "theme"

    private val dayOptions = listOf(
        Calendar.MONDAY to "วันจันทร์",
        Calendar.TUESDAY to "วันอังคาร",
        Calendar.WEDNESDAY to "วันพุธ",
        Calendar.THURSDAY to "วันพฤหัสบดี",
        Calendar.FRIDAY to "วันศุกร์",
        Calendar.SATURDAY to "วันเสาร์",
        Calendar.SUNDAY to "วันอาทิตย์"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        currentMode = ThemeHelper.getMode(this)
        currentAccent = ThemeHelper.getAccent(this)
        currentOpacity = ThemeHelper.getOpacity(this)

        val tabTheme = findViewById<TextView>(R.id.tab_theme)
        val tabSchedule = findViewById<TextView>(R.id.tab_schedule)
        val sectionTheme = findViewById<LinearLayout>(R.id.section_theme)
        val sectionSchedule = findViewById<LinearLayout>(R.id.section_schedule)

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

        val btnAddClass = findViewById<TextView>(R.id.btn_add_class)
        val btnEditTerm = findViewById<TextView>(R.id.btn_edit_term)
        val btnResetSchedule = findViewById<TextView>(R.id.btn_reset_schedule)

        fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

        fun makePillDrawable(fillColor: Int, radiusDp: Int = 21): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(radiusDp).toFloat()
                setColor(fillColor)
            }
        }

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

        fun refreshHeaderAndPreview() {
            val term = ScheduleRepository.getTermLabel(this)
            findViewById<TextView>(R.id.tv_app_header_title).text = "ตารางเรียน (${term.replace("ภาค ", "")})"
            findViewById<TextView>(R.id.tv_current_term_display).text = term
            findViewById<TextView>(R.id.preview_footer).text = term

            val firstClass = ScheduleRepository.getAllClasses(this)
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes() }))
                .firstOrNull()
            if (firstClass != null) {
                val dayName = ScheduleWidgetProvider.thaiDays[firstClass.dayOfWeek] ?: ""
                val countOnDay = ScheduleRepository.getClassesForDay(this, firstClass.dayOfWeek).size
                findViewById<TextView>(R.id.preview_day).text = "$dayName • $countOnDay คาบ"
                findViewById<TextView>(R.id.preview_title).text = "${firstClass.code} ${firstClass.name}"
                findViewById<TextView>(R.id.preview_sub).text = "ห้อง ${firstClass.room}  |  ${firstClass.timeRangeStr()}"
            }
        }

        fun renderScheduleList() {
            val container = findViewById<LinearLayout>(R.id.container_schedule_list)
            container.removeAllViews()

            val activePillFill = Color.parseColor("#2B7DE9")
            val subtleFill = Color.parseColor("#1A8E8E93")
            val badgeFill = Color.parseColor("#288E8E93")

            var totalCount = 0
            for ((dayCode, dayName) in dayOptions) {
                val classes = ScheduleRepository.getClassesForDay(this, dayCode)
                if (classes.isEmpty()) continue
                totalCount += classes.size

                val dayHeader = TextView(this).apply {
                    text = "$dayName (${classes.size} คาบ)"
                    textSize = 15f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                    setPadding(dp(4), dp(12), dp(4), dp(6))
                }
                container.addView(dayHeader)

                for (cls in classes) {
                    val card = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = makePillDrawable(subtleFill, 20)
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
                        text = "${cls.code} ${cls.name}"
                        textSize = 15f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                    }

                    val subTv = TextView(this).apply {
                        text = "ห้อง ${cls.room}  •  ${cls.timeRangeStr()}"
                        textSize = 13f
                        alpha = 0.75f
                        setPadding(0, dp(3), 0, 0)
                    }

                    infoCol.addView(titleTv)
                    infoCol.addView(subTv)

                    val editBtn = TextView(this).apply {
                        text = "แก้ไข"
                        textSize = 12f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        setTextColor(activePillFill)
                        background = makePillDrawable(badgeFill, 14)
                        setPadding(dp(12), dp(6), dp(12), dp(6))
                        setOnClickListener {
                            showClassEditorDialog(cls) {
                                renderScheduleList()
                                refreshHeaderAndPreview()
                                ScheduleWidgetProvider.updateAllWidgets(this@MainActivity)
                            }
                        }
                    }

                    val delBtn = TextView(this).apply {
                        text = "ลบ"
                        textSize = 12f
                        setTypeface(null, android.graphics.Typeface.BOLD)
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
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("ลบรายวิชา")
                                .setMessage("ต้องการลบ ${cls.code} ${cls.name} ออกจากตารางเรียนใช่ไหม?")
                                .setPositiveButton("ลบ") { _, _ ->
                                    ScheduleRepository.deleteClass(this@MainActivity, cls.id)
                                    renderScheduleList()
                                    refreshHeaderAndPreview()
                                    ScheduleWidgetProvider.updateAllWidgets(this@MainActivity)
                                    Toast.makeText(this@MainActivity, "ลบรายวิชาแล้ว", Toast.LENGTH_SHORT).show()
                                }
                                .setNegativeButton("ยกเลิก", null)
                                .show()
                        }
                    }

                    card.addView(infoCol)
                    card.addView(editBtn)
                    card.addView(delBtn)
                    container.addView(card)
                }
            }

            if (totalCount == 0) {
                val emptyTv = TextView(this).apply {
                    text = "ยังไม่มีรายวิชาในตาราง กดปุ่ม '+ เพิ่มรายวิชาใหม่' ด้านบนได้เลย"
                    gravity = Gravity.CENTER
                    textSize = 14f
                    alpha = 0.65f
                    setPadding(dp(16), dp(32), dp(16), dp(32))
                }
                container.addView(emptyTv)
            }
        }

        fun refreshUI() {
            ThemeHelper.savePrefs(this, currentMode, currentAccent, currentOpacity)
            val colors = ThemeHelper.resolveColors(this)
            val activePillFill = Color.parseColor("#2B7DE9")
            val inactivePillFill = Color.parseColor("#248E8E93")

            // Tabs styling
            val isThemeTab = (activeTab == "theme")
            tabTheme.background = makePillDrawable(if (isThemeTab) activePillFill else inactivePillFill, 22)
            tabTheme.setTextColor(if (isThemeTab) Color.WHITE else Color.parseColor("#8E8E93"))
            tabSchedule.background = makePillDrawable(if (!isThemeTab) activePillFill else inactivePillFill, 22)
            tabSchedule.setTextColor(if (!isThemeTab) Color.WHITE else Color.parseColor("#8E8E93"))

            sectionTheme.visibility = if (isThemeTab) View.VISIBLE else View.GONE
            sectionSchedule.visibility = if (!isThemeTab) View.VISIBLE else View.GONE

            // Preview card
            val previewCard = findViewById<LinearLayout>(R.id.preview_card)
            previewCard.background = makePillDrawable(colors.bgColor, 24)

            findViewById<TextView>(R.id.preview_day).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_title).setTextColor(colors.titleColor)
            findViewById<TextView>(R.id.preview_sub).setTextColor(colors.subTextColor)
            findViewById<TextView>(R.id.preview_footer).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_countdown).setTextColor(colors.accentColor)

            val badge = findViewById<TextView>(R.id.preview_badge)
            badge.setBackgroundResource(colors.badgeBgRes)
            badge.setTextColor(colors.badgeTextColor)

            // Mode Pills
            for ((key, btn) in listOf("auto" to btnModeAuto, "dark" to btnModeDark, "light" to btnModeLight)) {
                val selected = (key == currentMode)
                btn.background = makePillDrawable(if (selected) activePillFill else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            // Opacity Pills
            for ((key, btn) in listOf("solid" to btnOpSolid, "semi" to btnOpSemi, "glass" to btnOpGlass)) {
                val selected = (key == currentOpacity)
                btn.background = makePillDrawable(if (selected) activePillFill else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            // Swatches
            swatchGold.background = makeSwatchDrawable("#F5D08A", currentAccent == "gold", activePillFill)
            swatchBlue.background = makeSwatchDrawable("#64A8FF", currentAccent == "blue", activePillFill)
            swatchPurple.background = makeSwatchDrawable("#C4B5FD", currentAccent == "purple", activePillFill)
            swatchGreen.background = makeSwatchDrawable("#6EE7B7", currentAccent == "green", activePillFill)
            swatchPink.background = makeSwatchDrawable("#F9A8D4", currentAccent == "pink", activePillFill)

            tvColorName.text = when (currentAccent) {
                "blue" -> "ฟ้า One UI"
                "purple" -> "ม่วงพาสเทล"
                "green" -> "เขียวมิ้นต์"
                "pink" -> "ชมพูโรส"
                else -> "ครีมอุ่น"
            }

            btnSave.background = makePillDrawable(activePillFill, 26)
            btnAddClass.background = makePillDrawable(activePillFill, 25)
            btnEditTerm.background = makePillDrawable(inactivePillFill, 18)
            btnResetSchedule.background = makePillDrawable(inactivePillFill, 22)

            refreshHeaderAndPreview()
            if (!isThemeTab) {
                renderScheduleList()
            }
        }

        tabTheme.setOnClickListener { activeTab = "theme"; refreshUI() }
        tabSchedule.setOnClickListener { activeTab = "schedule"; refreshUI() }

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
            Toast.makeText(this, "บันทึกและอัปเดตวิดเจ็ตเรียบร้อย!", Toast.LENGTH_SHORT).show()
        }

        btnAddClass.setOnClickListener {
            showClassEditorDialog(null) {
                renderScheduleList()
                refreshHeaderAndPreview()
                ScheduleWidgetProvider.updateAllWidgets(this)
            }
        }

        btnEditTerm.setOnClickListener {
            val input = EditText(this).apply {
                setText(ScheduleRepository.getTermLabel(this@MainActivity))
                hint = "เช่น ภาค 1/2570"
            }
            AlertDialog.Builder(this)
                .setTitle("แก้ไขชื่อภาคการศึกษา")
                .setView(input)
                .setPositiveButton("บันทึก") { _, _ ->
                    ScheduleRepository.setTermLabel(this, input.text.toString())
                    refreshHeaderAndPreview()
                    ScheduleWidgetProvider.updateAllWidgets(this)
                    Toast.makeText(this, "อัปเดตชื่อภาคแล้ว", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("ยกเลิก", null)
                .show()
        }

        btnResetSchedule.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("รีเซ็ตตารางเรียน")
                .setMessage("ต้องการล้างรายวิชาที่แก้ไขและกลับไปใช้ตารางเรียนภาค 2/2569 เริ่มต้นใช่ไหม?")
                .setPositiveButton("รีเซ็ต") { _, _ ->
                    ScheduleRepository.resetToDefault(this)
                    renderScheduleList()
                    refreshHeaderAndPreview()
                    ScheduleWidgetProvider.updateAllWidgets(this)
                    Toast.makeText(this, "คืนค่าตารางเรียนเริ่มต้นแล้ว", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("ยกเลิก", null)
                .show()
        }

        refreshUI()
        checkGitHubReleaseUpdate()
    }

    private fun showClassEditorDialog(existing: ClassItem?, onSaved: () -> Unit) {
        val dp = { v: Int -> (v * resources.displayMetrics.density).toInt() }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(8))
        }

        val daySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                dayOptions.map { it.second }
            )
            if (existing != null) {
                val idx = dayOptions.indexOfFirst { it.first == existing.dayOfWeek }
                if (idx != -1) setSelection(idx)
            }
        }

        val etCode = EditText(this).apply {
            hint = "รหัสวิชา (เช่น CDM2403)"
            setText(existing?.code ?: "")
        }

        val etName = EditText(this).apply {
            hint = "ชื่อวิชา (เช่น การสื่อสารเพื่อจัดการฯ)"
            setText(existing?.name ?: "")
        }

        val etRoom = EditText(this).apply {
            hint = "ห้องเรียน (เช่น SKB502)"
            setText(existing?.room ?: "")
        }

        var startH = existing?.startHour ?: 9
        var startM = existing?.startMin ?: 30
        var endH = existing?.endHour ?: 11
        var endM = existing?.endMin ?: 20

        val btnStartTime = TextView(this).apply {
            text = String.format("เวลาเริ่มเรียน: %02d:%02d น. (แตะเพื่อเปลี่ยน)", startH, startM)
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#2B7DE9"))
            setPadding(0, dp(12), 0, dp(8))
            setOnClickListener {
                TimePickerDialog(this@MainActivity, { _, h, m ->
                    startH = h
                    startM = m
                    text = String.format("เวลาเริ่มเรียน: %02d:%02d น.", startH, startM)
                }, startH, startM, true).show()
            }
        }

        val btnEndTime = TextView(this).apply {
            text = String.format("เวลาเลิกเรียน: %02d:%02d น. (แตะเพื่อเปลี่ยน)", endH, endM)
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#2B7DE9"))
            setPadding(0, dp(8), 0, dp(8))
            setOnClickListener {
                TimePickerDialog(this@MainActivity, { _, h, m ->
                    endH = h
                    endM = m
                    text = String.format("เวลาเลิกเรียน: %02d:%02d น.", endH, endM)
                }, endH, endM, true).show()
            }
        }

        container.addView(daySpinner)
        container.addView(etCode)
        container.addView(etName)
        container.addView(etRoom)
        container.addView(btnStartTime)
        container.addView(btnEndTime)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "เพิ่มรายวิชาใหม่" else "แก้ไขรายวิชา")
            .setView(container)
            .setPositiveButton("บันทึก") { _, _ ->
                val code = etCode.text.toString().trim().ifEmpty { "SUBJ" }
                val name = etName.text.toString().trim().ifEmpty { "รายวิชาใหม่" }
                val room = etRoom.text.toString().trim().ifEmpty { "-" }
                val selectedDay = dayOptions[daySpinner.selectedItemPosition].first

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
                ScheduleRepository.upsertClass(this, item)
                onSaved()
                Toast.makeText(this, "บันทึกรายวิชาและอัปเดตวิดเจ็ตแล้ว", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("ยกเลิก", null)
            .show()
    }

    private fun checkGitHubReleaseUpdate() {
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
                    val latestVerNum = tagName.removePrefix("v").toDoubleOrNull() ?: 0.0
                    val currentVerName = packageManager.getPackageInfo(packageName, 0).versionName ?: "5.0"
                    val currentVerNum = currentVerName.toDoubleOrNull() ?: 5.0

                    if (latestVerNum > currentVerNum) {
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
                            val btnDownload = findViewById<TextView>(R.id.btn_download_update)
                            val dp = { v: Int -> (v * resources.displayMetrics.density).toInt() }

                            tvTitle.text = "พบเวอร์ชันใหม่ ($tagName) บน GitHub!"
                            btnDownload.background = GradientDrawable().apply {
                                shape = GradientDrawable.RECTANGLE
                                cornerRadius = dp(18).toFloat()
                                setColor(Color.parseColor("#2B7DE9"))
                            }
                            btnDownload.setOnClickListener {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkDownloadUrl)))
                            }
                            banner.visibility = View.VISIBLE
                        }
                    }
                }
            } catch (_: Exception) {
                // Offline or unreachable: stay silent
            }
        }
    }
}
