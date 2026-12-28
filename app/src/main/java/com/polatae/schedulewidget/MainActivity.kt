package com.polatae.schedulewidget

import android.app.Activity
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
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

    private var draftClasses: MutableList<ClassItem> = mutableListOf()
    private var draftTermLabel: String = "ภาค 2/2569"
    private var pendingChangeCount: Int = 0
    private var modifiedIds: MutableSet<String> = mutableSetOf()

    private val dayOptions = listOf(
        Triple(Calendar.MONDAY, "จ.", "วันจันทร์"),
        Triple(Calendar.TUESDAY, "อ.", "วันอังคาร"),
        Triple(Calendar.WEDNESDAY, "พ.", "วันพุธ"),
        Triple(Calendar.THURSDAY, "พฤ.", "วันพฤหัสบดี"),
        Triple(Calendar.FRIDAY, "ศ.", "วันศุกร์"),
        Triple(Calendar.SATURDAY, "ส.", "วันเสาร์"),
        Triple(Calendar.SUNDAY, "อา.", "วันอาทิตย์")
    )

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

    private fun loadSavedIntoDraft() {
        draftClasses = ScheduleRepository.getAllClasses(this).toMutableList()
        draftTermLabel = ScheduleRepository.getTermLabel(this)
        pendingChangeCount = 0
        modifiedIds.clear()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        currentMode = ThemeHelper.getMode(this)
        currentAccent = ThemeHelper.getAccent(this)
        currentOpacity = ThemeHelper.getOpacity(this)
        loadSavedIntoDraft()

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
        val btnDiscardChanges = findViewById<TextView>(R.id.btn_discard_changes)
        val btnCommitSchedule = findViewById<TextView>(R.id.btn_commit_schedule)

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

        fun updateUnsavedBanner() {
            val cardUnsaved = findViewById<LinearLayout>(R.id.card_unsaved_changes)
            val tvUnsavedTitle = findViewById<TextView>(R.id.tv_unsaved_title)
            val tvUnsavedSub = findViewById<TextView>(R.id.tv_unsaved_sub)
            val scrollContent = findViewById<LinearLayout>(R.id.main_scroll_content)

            if (pendingChangeCount > 0 && activeTab == "schedule") {
                val isDark = isSystemDark()
                val floatingBg = if (isDark) Color.parseColor("#F526231C") else Color.parseColor("#F7FFFBF0")
                val warnStroke = Color.parseColor("#F5D08A")
                val discardBg = if (isDark) Color.parseColor("#3A3A3C") else Color.parseColor("#E5E5EA")
                val discardFg = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")

                cardUnsaved.background = makePillDrawable(floatingBg, 24, warnStroke, 2)
                tvUnsavedTitle.text = "มีการเปลี่ยนแปลงที่ยังไม่บันทึก ($pendingChangeCount รายการ)"
                tvUnsavedTitle.setTextColor(if (isDark) Color.parseColor("#F5D08A") else Color.parseColor("#A16A0B"))
                tvUnsavedSub.setTextColor(if (isDark) Color.parseColor("#E5E5EA") else Color.parseColor("#3A3A3C"))

                btnDiscardChanges.background = makePillDrawable(discardBg, 18)
                btnDiscardChanges.setTextColor(discardFg)
                btnCommitSchedule.background = makePillDrawable(Color.parseColor("#2B7DE9"), 18)

                cardUnsaved.visibility = View.VISIBLE
                scrollContent.setPadding(dp(20), dp(20), dp(20), dp(148))
            } else {
                cardUnsaved.visibility = View.GONE
                scrollContent.setPadding(dp(20), dp(20), dp(20), dp(28))
            }
        }

        fun refreshHeaderAndPreview() {
            val savedTerm = ScheduleRepository.getTermLabel(this)
            findViewById<TextView>(R.id.tv_app_header_title).text = "ตารางเรียน (${draftTermLabel.replace("ภาค ", "")})"
            findViewById<TextView>(R.id.tv_current_term_display).text =
                if (draftTermLabel != savedTerm) "$draftTermLabel (แก้ไขแล้ว)" else draftTermLabel
            findViewById<TextView>(R.id.preview_footer).text = savedTerm

            val firstSavedClass = ScheduleRepository.getAllClasses(this)
                .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes() }))
                .firstOrNull()
            if (firstSavedClass != null) {
                val dayName = ScheduleWidgetProvider.thaiDays[firstSavedClass.dayOfWeek] ?: ""
                val countOnDay = ScheduleRepository.getClassesForDay(this, firstSavedClass.dayOfWeek).size
                findViewById<TextView>(R.id.preview_day).text = "$dayName • $countOnDay คาบ"
                findViewById<TextView>(R.id.preview_title).text = "${firstSavedClass.code} ${firstSavedClass.name}"
                findViewById<TextView>(R.id.preview_sub).text = "ห้อง ${firstSavedClass.room}  |  ${firstSavedClass.timeRangeStr()}"
            }
        }

        fun renderScheduleList() {
            val container = findViewById<LinearLayout>(R.id.container_schedule_list)
            container.removeAllViews()

            val activePillFill = Color.parseColor("#2B7DE9")
            val subtleFill = Color.parseColor("#1A8E8E93")
            val modifiedFill = if (isSystemDark()) Color.parseColor("#232B3A") else Color.parseColor("#EBF3FE")
            val badgeFill = Color.parseColor("#288E8E93")

            var totalCount = 0
            for ((dayCode, _, dayName) in dayOptions) {
                val classes = draftClasses
                    .filter { it.dayOfWeek == dayCode }
                    .sortedBy { it.startMinutes() }
                if (classes.isEmpty()) continue
                totalCount += classes.size

                val dayHeader = TextView(this).apply {
                    text = "$dayName (${classes.size} คาบ)"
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
                            makePillDrawable(modifiedFill, 20, activePillFill)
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
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(activePillFill)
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
                        text = "ลบ"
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
                            showOneUIConfirmDialog(
                                title = "ลบรายวิชา (ชั่วคราว)",
                                message = "ต้องการนำ ${cls.code} ${cls.name} ออกจากรายการใช่ไหม? (จะอัปเดตวิดเจ็ตเมื่อกดบันทึก)",
                                confirmText = "นำออก",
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

            val isThemeTab = (activeTab == "theme")
            tabTheme.background = makePillDrawable(if (isThemeTab) activePillFill else inactivePillFill, 22)
            tabTheme.setTextColor(if (isThemeTab) Color.WHITE else Color.parseColor("#8E8E93"))
            tabSchedule.background = makePillDrawable(if (!isThemeTab) activePillFill else inactivePillFill, 22)
            tabSchedule.setTextColor(if (!isThemeTab) Color.WHITE else Color.parseColor("#8E8E93"))

            sectionTheme.visibility = if (isThemeTab) View.VISIBLE else View.GONE
            sectionSchedule.visibility = if (!isThemeTab) View.VISIBLE else View.GONE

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

            for ((key, btn) in listOf("auto" to btnModeAuto, "dark" to btnModeDark, "light" to btnModeLight)) {
                val selected = (key == currentMode)
                btn.background = makePillDrawable(if (selected) activePillFill else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            for ((key, btn) in listOf("solid" to btnOpSolid, "semi" to btnOpSemi, "glass" to btnOpGlass)) {
                val selected = (key == currentOpacity)
                btn.background = makePillDrawable(if (selected) activePillFill else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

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
            updateUnsavedBanner()
            if (!isThemeTab) {
                renderScheduleList()
            }
        }

        fun commitAllStagedChanges() {
            ScheduleRepository.commitBatchChanges(this, draftClasses, draftTermLabel)
            loadSavedIntoDraft()
            updateUnsavedBanner()
            renderScheduleList()
            refreshHeaderAndPreview()
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "บันทึกตารางเรียนและอัปเดตวิดเจ็ตเรียบร้อย!", Toast.LENGTH_SHORT).show()
        }

        tabTheme.setOnClickListener {
            if (activeTab == "schedule" && pendingChangeCount > 0) {
                showUnsavedGuardDialog(
                    onSaveNow = {
                        commitAllStagedChanges()
                        activeTab = "theme"
                        refreshUI()
                    },
                    onDiscard = {
                        loadSavedIntoDraft()
                        activeTab = "theme"
                        refreshUI()
                    }
                )
            } else {
                activeTab = "theme"
                refreshUI()
            }
        }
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
            Toast.makeText(this, "บันทึกธีมและอัปเดตวิดเจ็ตเรียบร้อย!", Toast.LENGTH_SHORT).show()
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
            showOneUIConfirmDialog(
                title = "ยืนยันการบันทึกตารางเรียน",
                message = "คุณมีการเปลี่ยนแปลงทั้งหมด $pendingChangeCount รายการ ต้องการบันทึกและอัปเดตวิดเจ็ตบนหน้าจอโฮมใช่ไหม?",
                confirmText = "บันทึกและอัปเดต",
                isDestructive = false
            ) {
                commitAllStagedChanges()
            }
        }

        btnDiscardChanges.setOnClickListener {
            showOneUIConfirmDialog(
                title = "ย้อนกลับทั้งหมด",
                message = "ต้องการยกเลิกการเปลี่ยนแปลงทั้ง $pendingChangeCount รายการ และกลับไปใช้ข้อมูลล่าสุดที่บันทึกไว้ใช่ไหม?",
                confirmText = "ย้อนกลับ",
                isDestructive = true
            ) {
                loadSavedIntoDraft()
                updateUnsavedBanner()
                renderScheduleList()
                refreshHeaderAndPreview()
                Toast.makeText(this, "ย้อนกลับเป็นตารางเดิมแล้ว", Toast.LENGTH_SHORT).show()
            }
        }

        btnResetSchedule.setOnClickListener {
            showOneUIConfirmDialog(
                title = "รีเซ็ตเป็นตารางเริ่มต้น",
                message = "ต้องการดึงรายวิชาภาค 2/2569 เริ่มต้นกลับมาใส่ในรายการใช่ไหม? (ต้องกดบันทึกด้านล่างเพื่ออัปเดตวิดเจ็ต)",
                confirmText = "ดึงค่าเริ่มต้น",
                isDestructive = true
            ) {
                draftClasses = ScheduleRepository.getDefaultSeedClasses().toMutableList()
                draftTermLabel = "ภาค 2/2569"
                modifiedIds.clear()
                pendingChangeCount++
                updateUnsavedBanner()
                renderScheduleList()
                refreshHeaderAndPreview()
            }
        }

        refreshUI()
        checkGitHubReleaseUpdate()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (pendingChangeCount > 0) {
            showUnsavedGuardDialog(
                onSaveNow = {
                    ScheduleRepository.commitBatchChanges(this, draftClasses, draftTermLabel)
                    ScheduleWidgetProvider.updateAllWidgets(this)
                    Toast.makeText(this, "บันทึกและอัปเดตวิดเจ็ตเรียบร้อย!", Toast.LENGTH_SHORT).show()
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
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val msgColor = if (isDark) Color.parseColor("#D1D1D6") else Color.parseColor("#3A3A3C")
        val (dialog, card) = createStyledDialog()

        val tvTitle = TextView(this).apply {
            text = "คุณยังไม่ได้กดบันทึกตารางเรียน"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        val tvMsg = TextView(this).apply {
            text = "คุณมีการเปลี่ยนแปลงทั้งหมด $pendingChangeCount รายการ ต้องการบันทึกและอัปเดตวิดเจ็ตก่อนออกจากหน้านี้ใช่ไหม?"
            textSize = 15f
            setTextColor(msgColor)
            setPadding(0, dp(10), 0, dp(6))
        }
        card.addView(tvTitle)
        card.addView(tvMsg)

        val actions = buildDialogActionRow(
            cancelText = "ละทิ้ง (ย้อนกลับ)",
            confirmText = "บันทึกเลย",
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

    private fun createStyledDialog(): Pair<Dialog, LinearLayout> {
        val isDark = isSystemDark()
        val sheetBg = if (isDark) Color.parseColor("#1C1C1E") else Color.parseColor("#FFFFFF")

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val outerWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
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
            setGravity(Gravity.BOTTOM)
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
        val confirmBg = if (isDestructive) Color.parseColor("#FF453A") else Color.parseColor("#2B7DE9")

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
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val labelColor = if (isDark) Color.parseColor("#AEAEB2") else Color.parseColor("#636366")
        val pillUnselectedBg = if (isDark) Color.parseColor("#2C2C2E") else Color.parseColor("#F2F2F7")
        val pillSelectedBg = Color.parseColor("#2B7DE9")

        val (dialog, card) = createStyledDialog()

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val tvTitle = TextView(this).apply {
            text = if (existing == null) "เพิ่มรายวิชาใหม่" else "แก้ไขรายวิชา"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        content.addView(tvTitle)

        var selectedDay = existing?.dayOfWeek ?: Calendar.MONDAY
        val tvDayHeader = TextView(this).apply {
            val fullDay = dayOptions.firstOrNull { it.first == selectedDay }?.third ?: "วันจันทร์"
            text = "วันเรียน • เลือกอยู่: $fullDay"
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
            val fullDay = dayOptions.firstOrNull { it.first == selectedDay }?.third ?: ""
            tvDayHeader.text = "วันเรียน • เลือกอยู่: $fullDay"
            for ((code, btn) in dayButtons) {
                val active = (code == selectedDay)
                btn.background = makePillDrawable(if (active) pillSelectedBg else pillUnselectedBg, 14)
                btn.setTextColor(if (active) Color.WHITE else labelColor)
            }
        }

        for ((dayCode, shortLabel, _) in dayOptions) {
            val btn = TextView(this).apply {
                text = shortLabel
                textSize = 13f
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

        val (codeBox, etCode) = buildLabeledInputBox("รหัสวิชา", "เช่น CDM2403", existing?.code ?: "", isDark)
        val (nameBox, etName) = buildLabeledInputBox("ชื่อวิชา", "เช่น การสื่อสารเพื่อจัดการความสัมพันธ์", existing?.name ?: "", isDark)
        val (roomBox, etRoom) = buildLabeledInputBox("ห้องเรียน / ตึกเรียน", "เช่น SKB502", existing?.room ?: "", isDark)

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
            text = "เวลาเริ่มเรียน"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(labelColor)
        }
        val tvStartValue = TextView(this).apply {
            text = String.format("%02d:%02d น.", startH, startM)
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
                tvStartValue.text = String.format("%02d:%02d น.", startH, startM)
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
            text = "เวลาเลิกเรียน"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(labelColor)
        }
        val tvEndValue = TextView(this).apply {
            text = String.format("%02d:%02d น.", endH, endM)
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
                tvEndValue.text = String.format("%02d:%02d น.", endH, endM)
            }, endH, endM, true).show()
        }

        timeRow.addView(leftTimeCard)
        timeRow.addView(rightTimeCard)
        content.addView(timeRow)

        val actions = buildDialogActionRow(
            cancelText = "ยกเลิก",
            confirmText = "ตกลง",
            isDestructive = false,
            isDark = isDark,
            onCancel = { dialog.dismiss() },
            onConfirm = {
                val code = etCode.text.toString().trim().ifEmpty { "SUBJ" }
                val name = etName.text.toString().trim().ifEmpty { "รายวิชาใหม่" }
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
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val (dialog, card) = createStyledDialog()

        val tvTitle = TextView(this).apply {
            text = "แก้ไขชื่อภาคการศึกษา"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(titleColor)
        }
        card.addView(tvTitle)

        val (termBox, etTerm) = buildLabeledInputBox(
            label = "ชื่อภาคการศึกษา (แสดงมุมซ้ายล่างของวิดเจ็ต)",
            hintText = "เช่น ภาค 1/2570",
            initialValue = currentTerm,
            isDark = isDark
        )
        card.addView(termBox)

        val actions = buildDialogActionRow(
            cancelText = "ยกเลิก",
            confirmText = "ตกลง",
            isDestructive = false,
            isDark = isDark,
            onCancel = { dialog.dismiss() },
            onConfirm = {
                val updated = etTerm.text.toString().trim().ifEmpty { "ตารางเรียน" }
                dialog.dismiss()
                onDone(updated)
            }
        )
        card.addView(actions)
        dialog.show()
    }

    private fun showOneUIConfirmDialog(
        title: String,
        message: String,
        confirmText: String,
        isDestructive: Boolean,
        onConfirmed: () -> Unit
    ) {
        val isDark = isSystemDark()
        val titleColor = if (isDark) Color.WHITE else Color.parseColor("#1C1C1E")
        val msgColor = if (isDark) Color.parseColor("#D1D1D6") else Color.parseColor("#3A3A3C")
        val (dialog, card) = createStyledDialog()

        val tvTitle = TextView(this).apply {
            text = title
            textSize = 20f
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
            cancelText = "ยกเลิก",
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
                    val currentVerName = packageManager.getPackageInfo(packageName, 0).versionName ?: "5.3"
                    val currentVerNum = currentVerName.toDoubleOrNull() ?: 5.3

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

                            tvTitle.text = "พบเวอร์ชันใหม่ ($tagName) บน GitHub!"
                            btnDownload.background = makePillDrawable(Color.parseColor("#2B7DE9"), 18)
                            btnDownload.setOnClickListener {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkDownloadUrl)))
                            }
                            banner.visibility = View.VISIBLE
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}
