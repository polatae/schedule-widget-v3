package com.polatae.schedulewidget

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private var currentMode = "auto"
    private var currentAccent = "gold"
    private var currentOpacity = "solid"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        currentMode = ThemeHelper.getMode(this)
        currentAccent = ThemeHelper.getAccent(this)
        currentOpacity = ThemeHelper.getOpacity(this)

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

        fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

        fun makePillDrawable(fillColor: Int, strokeColor: Int = Color.TRANSPARENT): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(21).toFloat()
                setColor(fillColor)
                if (strokeColor != Color.TRANSPARENT) {
                    setStroke(dp(2), strokeColor)
                }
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

        fun refreshUI() {
            ThemeHelper.savePrefs(this, currentMode, currentAccent, currentOpacity)
            val colors = ThemeHelper.resolveColors(this)

            // Update Preview Card with rounded corners
            val previewCard = findViewById<LinearLayout>(R.id.preview_card)
            previewCard.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(colors.bgColor)
            }

            findViewById<TextView>(R.id.preview_day).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_title).setTextColor(colors.titleColor)
            findViewById<TextView>(R.id.preview_sub).setTextColor(colors.subTextColor)
            findViewById<TextView>(R.id.preview_footer).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_countdown).setTextColor(colors.accentColor)

            val badge = findViewById<TextView>(R.id.preview_badge)
            badge.setBackgroundResource(colors.badgeBgRes)
            badge.setTextColor(colors.badgeTextColor)

            val activePillFill = Color.parseColor("#2B7DE9")
            val inactivePillFill = Color.parseColor("#248E8E93")

            // Update Mode Pills
            val modeButtons = listOf(
                "auto" to btnModeAuto,
                "dark" to btnModeDark,
                "light" to btnModeLight
            )
            for ((key, btn) in modeButtons) {
                val selected = (key == currentMode)
                btn.background = makePillDrawable(if (selected) activePillFill else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            // Update Opacity Pills
            val opButtons = listOf(
                "solid" to btnOpSolid,
                "semi" to btnOpSemi,
                "glass" to btnOpGlass
            )
            for ((key, btn) in opButtons) {
                val selected = (key == currentOpacity)
                btn.background = makePillDrawable(if (selected) activePillFill else inactivePillFill)
                btn.setTextColor(if (selected) Color.WHITE else Color.parseColor("#8E8E93"))
            }

            // Update Swatch Circles
            val ringColor = Color.parseColor("#2B7DE9")
            swatchGold.background = makeSwatchDrawable("#F5D08A", currentAccent == "gold", ringColor)
            swatchBlue.background = makeSwatchDrawable("#64A8FF", currentAccent == "blue", ringColor)
            swatchPurple.background = makeSwatchDrawable("#C4B5FD", currentAccent == "purple", ringColor)
            swatchGreen.background = makeSwatchDrawable("#6EE7B7", currentAccent == "green", ringColor)
            swatchPink.background = makeSwatchDrawable("#F9A8D4", currentAccent == "pink", ringColor)

            tvColorName.text = when (currentAccent) {
                "blue" -> "ฟ้า One UI"
                "purple" -> "ม่วงพาสเทล"
                "green" -> "เขียวมิ้นต์"
                "pink" -> "ชมพูโรส"
                else -> "ครีมอุ่น"
            }

            // Save Button One UI Pill
            btnSave.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(26).toFloat()
                setColor(Color.parseColor("#2B7DE9"))
            }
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
            Toast.makeText(this, "อัปเดตสไตล์ One UI เรียบร้อย!", Toast.LENGTH_SHORT).show()
        }

        refreshUI()
    }
}
