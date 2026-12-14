package com.phantom.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.text.Editable
import android.text.TextWatcher

class MainActivity : Activity() {
    private val background = Color.rgb(8, 9, 13)
    private val tile = Color.rgb(24, 27, 37)
    private val accent = Color.rgb(174, 155, 255)
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private val iconPacks by lazy { IconPackManager(this) }
    private var selectedPack: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = background
        window.navigationBarColor = background
        showHome()
    }

    private fun showHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 34, 20, 16)
            setBackgroundColor(this@MainActivity.background)
        }
        root.addView(TextView(this).apply {
            text = "PHANTOM"
            textSize = 27f
            letterSpacing = .18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        root.addView(TextView(this).apply {
            text = "YOUR SPACE. YOUR RULES."
            textSize = 10f
            letterSpacing = .16f
            setTextColor(this@MainActivity.accent)
            setPadding(0, 3, 0, 20)
        })
        search = EditText(this).apply {
            hint = "Search apps"
            isSingleLine = true
            textSize = 15f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(16, 8, 16, 8)
            setBackgroundColor(this@MainActivity.tile)
        }
        root.addView(search, LinearLayout.LayoutParams(-1, 52))
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 14, 0, 12)
        }
        actions.addView(TextView(this).apply {
            text = "APP DRAWER"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.LTGRAY)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(Button(this).apply {
            text = "RECENTS"
            setOnClickListener { showRecentsInfo() }
        })
        actions.addView(Button(this).apply {
            text = "ICONS"
            setOnClickListener { showIconPacks() }
        })
        root.addView(actions)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderApps(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        setContentView(root)
        renderApps("")
    }

    private fun renderApps(filter: String) {
        list.removeAllViews()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        val activities = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }
        activities.filter { it.loadLabel(packageManager).toString().contains(filter, true) }.forEach { info ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 8, 12, 8)
                setBackgroundColor(tile)
            }
            val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
            val icon = selectedPack?.let { iconPacks.loadIcon(it, component) } ?: info.loadIcon(packageManager)
            row.addView(ImageView(this).apply { setImageDrawable(icon) }, LinearLayout.LayoutParams(44, 44))
            row.addView(TextView(this).apply {
                text = info.loadLabel(packageManager)
                textSize = 15f
                setTextColor(Color.WHITE)
                setPadding(14, 0, 0, 0)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.setOnClickListener {
                packageManager.getLaunchIntentForPackage(info.activityInfo.packageName)?.let { startActivity(it) }
            }
            list.addView(row, LinearLayout.LayoutParams(-1, 62).apply { bottomMargin = 6 })
        }
    }

    private fun showIconPacks() {
        val packs = iconPacks.findPacks()
        if (packs.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Icon packs")
                .setMessage("No compatible installed icon packs were detected. Install an ADW-compatible icon pack and check again.")
                .setPositiveButton("OK", null).show()
            return
        }
        val labels = (listOf("System icons") + packs.map { it.label }).toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose icon pack")
            .setItems(labels) { _, which ->
                selectedPack = if (which == 0) null else packs[which - 1].packageName
                renderApps(search.text.toString())
            }.show()
    }

    private fun showRecentsInfo() {
        AlertDialog.Builder(this).setTitle("Phantom Recents")
            .setMessage("Horizontal recent-app cards are the next milestone. Android 14 does not let a regular launcher replace Vivo's privileged system Recents screen or read its complete task snapshots.")
            .setPositiveButton("OK", null).show()
    }
}
