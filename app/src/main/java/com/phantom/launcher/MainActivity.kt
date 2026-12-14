package com.phantom.launcher

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ResolveInfo
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.Window
import android.widget.*
import android.util.LruCache
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Original Phantom UI inspired by modern customizable launchers. */
class MainActivity : Activity() {
    private val bg = Color.rgb(10, 11, 16)
    private val surface = Color.rgb(25, 27, 37)
    private val surface2 = Color.rgb(34, 36, 48)
    private val ink = Color.WHITE
    private val muted = Color.rgb(165, 168, 184)
    private val accent = Color.rgb(166, 145, 255)
    private val prefs by lazy { getSharedPreferences("phantom_settings", MODE_PRIVATE) }
    private val iconPacks by lazy { IconPackManager(this) }
    private var selectedPack: String? = null
    private var homeLayout = "Grid"
    private lateinit var appGrid: GridLayout
    private lateinit var drawerSearch: EditText
    private var allApps: List<ResolveInfo> = emptyList()
    private val iconCache = object : LruCache<String, android.graphics.drawable.Drawable>(180) {}
    private val iconWorkers = ThreadPoolExecutor(
        2, 2, 30, TimeUnit.SECONDS, LinkedBlockingQueue(64),
        ThreadPoolExecutor.DiscardOldestPolicy()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        selectedPack = prefs.getString("icon_pack", null)
        homeLayout = prefs.getString("home_layout", "Grid") ?: "Grid"
        loadApps()
        renderHome()
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        allApps = packageManager.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.ROOT) }
    }

    private fun rounded(color: Int, radius: Float = 24f) =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun label(text: String, size: Float, color: Int = ink, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

    private fun renderHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 22, 20, 12)
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        brand.addView(label("PHANTOM", 12f, accent, true))
        brand.addView(label(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()), 12f, muted))
        top.addView(brand, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(TextView(this).apply {
            text = "✦  Studio"
            textSize = 13f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(16, 11, 16, 11)
            background = rounded(surface2, 30f)
            setOnClickListener { showStudio() }
        })
        root.addView(top)
        root.addView(label("Your space.", 30f, ink, true).apply { setPadding(0, 26, 0, 2) })
        root.addView(label("Make it yours.", 14f, muted).apply { setPadding(0, 0, 0, 18) })
        root.addView(TextView(this).apply {
            text = "⌕     Search apps"
            textSize = 15f
            setTextColor(muted)
            setPadding(17, 15, 17, 15)
            background = rounded(surface, 18f)
            setOnClickListener { showDrawer() }
        })
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 22, 0, 12)
        }
        section.addView(label(homeLayout.uppercase(Locale.ROOT), 11f, muted, true), LinearLayout.LayoutParams(0, -2, 1f))
        section.addView(label("EDIT", 11f, accent, true).apply { setOnClickListener { showStudio() } })
        root.addView(section)

        val scroll = ScrollView(this)
        appGrid = GridLayout(this).apply { columnCount = if (homeLayout == "Minimal") 2 else if (homeLayout == "List") 1 else 4 }
        scroll.addView(appGrid)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        populateHomeGrid()

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(8, 10, 8, 10)
            background = rounded(surface, 25f)
        }
        listOf(
            Pair("⌕\nSearch") { showDrawer() },
            Pair("✦\nStudio") { showStudio() },
            Pair("⚙\nSettings") { showSettings() }
        ).forEach { item ->
            bottom.addView(TextView(this).apply {
                text = item.first
                gravity = Gravity.CENTER
                textSize = 11f
                setTextColor(ink)
                setOnClickListener { item.second() }
            }, LinearLayout.LayoutParams(0, 52, 1f))
        }
        root.addView(bottom, LinearLayout.LayoutParams(-1, 64))
        setContentView(root)
    }

    private fun populateHomeGrid() {
        appGrid.removeAllViews()
        val count = appGrid.columnCount
        val width = (resources.displayMetrics.widthPixels - 40) / count
        val visible = when (homeLayout) {
            "Minimal" -> allApps.take(8)
            "List" -> allApps.take(12)
            else -> allApps.take(12)
        }
        visible.forEach { info ->
            appGrid.addView(appCell(info, homeLayout == "List"), GridLayout.LayoutParams().apply {
                this.width = if (homeLayout == "List") resources.displayMetrics.widthPixels - 40 else width
                height = if (homeLayout == "List") 62 else 104
                setMargins(0, 3, 0, 3)
            })
        }
    }

    private fun appCell(info: ResolveInfo, listMode: Boolean): LinearLayout {
        val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
        val key = component.flattenToString() + "|" + (selectedPack ?: "system")
        val iconView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(null)
            contentDescription = info.loadLabel(packageManager).toString()
            tag = key
        }
        val cached = iconCache.get(key)
        if (cached != null) iconView.setImageDrawable(cached)
        else {
            iconWorkers.execute {
                val drawable = (selectedPack?.let { iconPacks.loadIcon(it, component) })
                    ?: try { info.loadIcon(packageManager) } catch (_: Exception) { null }
                if (drawable != null) {
                    iconCache.put(key, drawable)
                    iconView.post {
                        if (iconView.tag == key) iconView.setImageDrawable(drawable)
                    }
                }
            }
        }
        return LinearLayout(this).apply {
            orientation = if (listMode) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(4, 7, 4, 7)
            addView(iconView, LinearLayout.LayoutParams(if (listMode) 42 else 43, if (listMode) 42 else 43))
            addView(label(info.loadLabel(packageManager).toString(), if (listMode) 14f else 11f).apply {
                gravity = if (listMode) Gravity.CENTER_VERTICAL else Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(if (listMode) 14 else 0, if (listMode) 0 else 7, 0, 0)
            })
            setOnClickListener { launchApp(info) }
            setOnLongClickListener { showAppActions(info); true }
        }
    }

    private fun launchApp(info: ResolveInfo) {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(info.activityInfo.packageName, info.activityInfo.name))
        try { startActivity(intent) } catch (_: Exception) {
            Toast.makeText(this, "Couldn't open app", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDrawer() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 22, 20, 12)
            setBackgroundColor(bg)
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heading.addView(label("All apps", 25f, ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(label("✕", 22f, muted).apply { setOnClickListener { dialog.dismiss() } })
        root.addView(heading)
        drawerSearch = EditText(this).apply {
            hint = "Search your apps"
            setTextColor(ink)
            setHintTextColor(muted)
            isSingleLine = true
            setPadding(14, 10, 14, 10)
            background = rounded(surface, 16f)
        }
        root.addView(drawerSearch, LinearLayout.LayoutParams(-1, 52).apply { topMargin = 18; bottomMargin = 12 })
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val gridMode = label("  Grid  ", 13f, accent, true).apply { setPadding(8, 8, 8, 8) }
        val listMode = label("  A–Z List  ", 13f, muted).apply { setPadding(8, 8, 8, 8) }
        modeRow.addView(gridMode); modeRow.addView(listMode); root.addView(modeRow)
        val scroll = ScrollView(this)
        val results = GridLayout(this).apply { columnCount = 4 }
        scroll.addView(results)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        var listModeOn = false
        fun render(query: String) {
            results.removeAllViews()
            results.columnCount = if (listModeOn) 1 else 4
            val filtered = allApps.filter { it.loadLabel(packageManager).toString().contains(query, true) }
            val cellWidth = (resources.displayMetrics.widthPixels - 40) / results.columnCount
            filtered.forEach { info ->
                results.addView(appCell(info, listModeOn), GridLayout.LayoutParams().apply {
                    width = if (listModeOn) resources.displayMetrics.widthPixels - 40 else cellWidth
                    height = if (listModeOn) 58 else 100
                })
            }
        }
        gridMode.setOnClickListener { listModeOn = false; gridMode.setTextColor(accent); listMode.setTextColor(muted); render(drawerSearch.text.toString()) }
        listMode.setOnClickListener { listModeOn = true; listMode.setTextColor(accent); gridMode.setTextColor(muted); render(drawerSearch.text.toString()) }
        drawerSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        render("")
        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.window?.setLayout(-1, (resources.displayMetrics.heightPixels * .94).toInt())
        dialog.window?.setGravity(Gravity.BOTTOM)
    }

    private fun showStudio() {
        AlertDialog.Builder(this).setTitle("Phantom Studio")
            .setItems(arrayOf("Home layout", "Icon packs", "Appearance", "App drawer")) { _, which ->
                when (which) {
                    0 -> chooseLayout()
                    1 -> chooseIconPack()
                    2 -> chooseAppearance()
                    3 -> showDrawer()
                }
            }.show()
    }

    private fun chooseLayout() {
        val layouts = arrayOf("Grid", "List", "Rooms", "Tiles", "Minimal")
        AlertDialog.Builder(this).setTitle("Choose home layout")
            .setSingleChoiceItems(layouts, layouts.indexOf(homeLayout)) { dialog, which ->
                homeLayout = layouts[which]
                prefs.edit().putString("home_layout", homeLayout).apply()
                dialog.dismiss()
                renderHome()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun chooseIconPack() {
        val packs = iconPacks.findPacks()
        val names = arrayOf("System icons") + packs.map { it.label }
        val selected = packs.indexOfFirst { it.packageName == selectedPack } + 1
        AlertDialog.Builder(this).setTitle("Icon appearance")
            .setSingleChoiceItems(names, selected) { dialog, which ->
                selectedPack = if (which == 0) null else packs[which - 1].packageName
                prefs.edit().putString("icon_pack", selectedPack).apply()
                dialog.dismiss()
                renderHome()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun chooseAppearance() {
        val choices = arrayOf("Midnight", "Graphite", "Violet")
        AlertDialog.Builder(this).setTitle("Choose appearance")
            .setItems(choices) { _, which ->
                prefs.edit().putString("appearance", choices[which]).apply()
                Toast.makeText(this, choices[which] + " selected; more controls are planned", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun showSettings() {
        AlertDialog.Builder(this).setTitle("Phantom settings")
            .setItems(arrayOf("Customize home", "Choose icon pack", "Open system Home settings")) { _, which ->
                when (which) {
                    0 -> showStudio()
                    1 -> chooseIconPack()
                    2 -> startActivity(Intent("android.settings.HOME_SETTINGS"))
                }
            }.show()
    }

    private fun showAppActions(info: ResolveInfo) {
        AlertDialog.Builder(this).setTitle(info.loadLabel(packageManager).toString())
            .setItems(arrayOf("Open app", "App info")) { _, which ->
                if (which == 0) launchApp(info) else {
                    val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    intent.data = android.net.Uri.parse("package:" + info.activityInfo.packageName)
                    startActivity(intent)
                }
            }.show()
    }
}
