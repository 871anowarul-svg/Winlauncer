package com.example.winlauncher

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    data class App(val label: String, val pkg: String, val icon: Drawable)

    private var all = listOf<App>()
    private var shown = listOf<App>()
    private lateinit var prefs: SharedPreferences
    private lateinit var search: EditText
    private lateinit var adapter: BaseAdapter
    private lateinit var landSwitch: Switch
    private var asked = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("p", MODE_PRIVATE)
        window.setBackgroundDrawable(
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF0B3D91.toInt(), 0xFF5B2EBB.toInt())
            )
        )
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
        }

        search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(0xAAFFFFFF.toInt())
            setTextColor(Color.WHITE)
            setSingleLine()
            visibility = View.GONE
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setBackgroundColor(0x66000000)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { filter(s.toString()) }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        root.addView(search, LinearLayout.LayoutParams(-1, -2))

        adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(i: Int) = shown[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, cv: View?, p: ViewGroup?): View {
                val a = shown[i]
                val box = LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }
                box.addView(ImageView(this@MainActivity).apply { setImageDrawable(a.icon) },
                    LinearLayout.LayoutParams(dp(44), dp(44)))
                box.addView(TextView(this@MainActivity).apply {
                    text = a.label
                    setTextColor(Color.WHITE)
                    textSize = 11f
                    maxLines = 2
                    gravity = Gravity.CENTER
                    setShadowLayer(3f, 0f, 1f, Color.BLACK)
                })
                return box
            }
        }
        val grid = GridView(this).apply {
            adapter = this@MainActivity.adapter
            numColumns = GridView.AUTO_FIT
            columnWidth = dp(88)
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnItemClickListener { _, _, i, _ -> launch(shown[i]) }
            setOnItemLongClickListener { _, _, i, _ ->
                startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + shown[i].pkg)))
                true
            }
        }
        root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xEE202024.toInt())
            setPadding(dp(8), 0, dp(12), 0)
        }
        bar.addView(TextView(this).apply {
            text = "\u229E"
            textSize = 24f
            setTextColor(0xFF60CDFF.toInt())
            gravity = Gravity.CENTER
            setOnClickListener { toggleSearch() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        landSwitch = Switch(this).apply {
            text = "All apps landscape  "
            setTextColor(Color.WHITE)
            textSize = 12f
            isChecked = prefs.getBoolean("land", true)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean("land", on).apply()
                if (on) startLandscape() else stopService(Intent(this@MainActivity, OrientationService::class.java))
            }
        }
        bar.addView(landSwitch)
        bar.addView(TextClock(this).apply {
            format12Hour = "h:mm a"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(dp(16), 0, 0, 0)
        })
        root.addView(bar, LinearLayout.LayoutParams(-1, dp(48)))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        loadApps()
        if (prefs.getBoolean("land", true)) startLandscape()
    }

    private fun startLandscape() {
        if (!Settings.canDrawOverlays(this)) {
            if (asked) return
            asked = true
            Toast.makeText(this, "Allow Display over other apps", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val i = Intent(this, OrientationService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    private fun loadApps() {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        all = packageManager.queryIntentActivities(i, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { App(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.loadIcon(packageManager)) }
            .sortedBy { it.label.lowercase() }
        filter(search.text.toString())
    }

    private fun filter(q: String) {
        val s = q.trim().lowercase()
        shown = if (s.isEmpty()) all else all.filter { it.label.lowercase().contains(s) }
        adapter.notifyDataSetChanged()
    }

    private fun toggleSearch() {
        if (search.visibility == View.VISIBLE) {
            search.setText(""); search.visibility = View.GONE
        } else {
            search.visibility = View.VISIBLE; search.requestFocus()
        }
    }

    private fun launch(a: App) {
        packageManager.getLaunchIntentForPackage(a.pkg)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(it)
        }
    }

    @Deprecated("home screen")
    override fun onBackPressed() {
        if (search.visibility == View.VISIBLE) toggleSearch()
    }
}