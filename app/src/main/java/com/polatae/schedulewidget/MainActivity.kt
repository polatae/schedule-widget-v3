package com.polatae.schedulewidget

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rgMode = findViewById<RadioGroup>(R.id.rg_theme_mode)
        val rgAccent = findViewById<RadioGroup>(R.id.rg_accent_color)
        val rgOpacity = findViewById<RadioGroup>(R.id.rg_opacity)
        val btnSave = findViewById<Button>(R.id.btn_save)

        // โหลดค่าที่บันทึกไว้
        when (ThemeHelper.getMode(this)) {
            "dark" -> rgMode.check(R.id.rb_dark)
            "light" -> rgMode.check(R.id.rb_light)
            else -> rgMode.check(R.id.rb_auto)
        }
        when (ThemeHelper.getAccent(this)) {
            "blue" -> rgAccent.check(R.id.rb_accent_blue)
            "purple" -> rgAccent.check(R.id.rb_accent_purple)
            "green" -> rgAccent.check(R.id.rb_accent_green)
            "pink" -> rgAccent.check(R.id.rb_accent_pink)
            else -> rgAccent.check(R.id.rb_accent_gold)
        }
        when (ThemeHelper.getOpacity(this)) {
            "semi" -> rgOpacity.check(R.id.rb_op_semi)
            "glass" -> rgOpacity.check(R.id.rb_op_glass)
            else -> rgOpacity.check(R.id.rb_op_solid)
        }

        fun getSelectedValues(): Triple<String, String, String> {
            val mode = when (rgMode.checkedRadioButtonId) {
                R.id.rb_dark -> "dark"
                R.id.rb_light -> "light"
                else -> "auto"
            }
            val accent = when (rgAccent.checkedRadioButtonId) {
                R.id.rb_accent_blue -> "blue"
                R.id.rb_accent_purple -> "purple"
                R.id.rb_accent_green -> "green"
                R.id.rb_accent_pink -> "pink"
                else -> "gold"
            }
            val opacity = when (rgOpacity.checkedRadioButtonId) {
                R.id.rb_op_semi -> "semi"
                R.id.rb_op_glass -> "glass"
                else -> "solid"
            }
            return Triple(mode, accent, opacity)
        }

        fun updatePreview() {
            val (m, a, o) = getSelectedValues()
            ThemeHelper.savePrefs(this, m, a, o)
            val colors = ThemeHelper.resolveColors(this)

            findViewById<LinearLayout>(R.id.preview_card).setBackgroundColor(colors.bgColor)
            findViewById<TextView>(R.id.preview_day).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_title).setTextColor(colors.titleColor)
            findViewById<TextView>(R.id.preview_sub).setTextColor(colors.subTextColor)
            findViewById<TextView>(R.id.preview_footer).setTextColor(colors.mutedTextColor)
            findViewById<TextView>(R.id.preview_countdown).setTextColor(colors.accentColor)

            val badge = findViewById<TextView>(R.id.preview_badge)
            badge.setBackgroundResource(colors.badgeBgRes)
            badge.setTextColor(colors.badgeTextColor)
        }

        updatePreview()

        rgMode.setOnCheckedChangeListener { _, _ -> updatePreview() }
        rgAccent.setOnCheckedChangeListener { _, _ -> updatePreview() }
        rgOpacity.setOnCheckedChangeListener { _, _ -> updatePreview() }

        btnSave.setOnClickListener {
            updatePreview()
            ScheduleWidgetProvider.updateAllWidgets(this)
            Toast.makeText(this, "บันทึกธีมสีและอัปเดตวิดเจ็ตแล้ว!", Toast.LENGTH_SHORT).show()
        }
    }
}
