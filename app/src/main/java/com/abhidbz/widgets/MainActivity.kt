package com.abhidbz.widgets

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.location.LocationManagerCompat
import java.util.Locale
import kotlin.concurrent.thread

/** Three pages: all designs, the widgets on the home screen, and the setup they share. */
class MainActivity : Activity() {
    private val ui = Ui(this)
    private val store by lazy { Store(this) }
    private lateinit var content: FrameLayout
    private val tabs = mutableListOf<TextView>()
    private var tab = TAB_WIDGETS
    private var style = Style.MINIMAL
    private var update: String? = null
    private var newest = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt(EXTRA_TAB) ?: intent.getIntExtra(EXTRA_TAB, TAB_WIDGETS)
        style = Style.entries[savedInstanceState?.getInt("style") ?: 0]
        content = FrameLayout(this)
        val bar = LinearLayout(this).apply { setPadding(0, ui.dp(6), 0, ui.dp(6)) }
        listOf(R.string.tab_widgets to R.drawable.ic_widgets, R.string.tab_placed to R.drawable.ic_placed,
            R.string.tab_setup to R.drawable.ic_setup).forEachIndexed { i, (label, icon) ->
            val v = ui.text(getString(label), 12f, weight = 500).apply {
                gravity = Gravity.CENTER
                setTextColor(getColorStateList(R.color.tab))
                setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0)
                compoundDrawablePadding = ui.dp(4)
                compoundDrawableTintList = getColorStateList(R.color.tab)
                setBackgroundResource(R.drawable.row)
                setPadding(0, ui.dp(8), 0, ui.dp(8))
                setOnClickListener { show(i) }
            }
            tabs += v
            bar.addView(v, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(content, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(bar)
        })
        show(tab)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasExtra(EXTRA_TAB)) show(intent.getIntExtra(EXTRA_TAB, TAB_WIDGETS))
    }

    override fun onSaveInstanceState(state: Bundle) {
        super.onSaveInstanceState(state)
        state.putInt(EXTRA_TAB, tab)
        state.putInt("style", style.ordinal)
    }

    override fun onResume() {
        super.onResume()
        if (tab != TAB_WIDGETS) show(tab)
        if (Updater.ids(this).isNotEmpty()) RefreshWorker.runNow(this)
        readSteps()
    }

    private fun show(index: Int) {
        val scroll = if (index == tab) content.getChildAt(0)?.scrollY ?: 0 else 0
        tab = index
        tabs.forEachIndexed { i, v -> v.isSelected = i == index }
        val page = when (index) {
            TAB_PLACED -> placed()
            TAB_SETUP -> setup()
            else -> widgets()
        }
        content.removeAllViews()
        content.addView(page)
        if (scroll > 0) page.post { page.scrollTo(0, scroll) }
    }

    private fun name(slot: Slot) = getString(R.string.grid_size, slot.columns, slot.rows)

    // ---- all designs ----

    private fun widgets(): View = with(ui) {
        page {
            header(R.string.app_name, R.string.widgets_subtitle)
            if (store.city.isEmpty() || (!Steps.allowed(this@MainActivity) && Steps.hasSensor(this@MainActivity))) {
                put(card(4) {
                    addView(row(getString(R.string.finish_setup), getString(R.string.finish_setup_text)) { show(TAB_SETUP) })
                }, 16)
            }
            val list = column()
            put(chips(Style.entries.toList(), style, { getString(it.label) }) {
                style = it
                fill(list)
            }, 18)
            put(list, 4)
            fill(list)
        }
    }

    private fun fill(list: LinearLayout) = with(ui) {
        list.removeAllViews()
        for (kind in Catalog.kinds(style)) {
            val spec = Spec(kind, style)
            val options = SizePreview.options(spec)
            val width = resources.displayMetrics.widthPixels - 2 * dp(20) - 2 * dp(12)
            val rows = kind.slots.maxOf { it.rows }
            var slot = kind.slots.first()
            val preview = image()
            // Holds the place while the picture is drawn
            preview.minimumHeight = (width / 360f * (rows * 96 + 16)).toInt()
            fun redraw() {
                val s = slot
                preview.contentDescription = "${getString(kind.label)}, ${name(s)}"
                draw(preview) { SizePreview.draw(this@MainActivity, s, options, width, rows) }
            }
            list.put(card(12) {
                put(preview)
                put(text(getString(kind.label), 18f, weight = 600), 12)
                put(chips(kind.slots, slot, ::name) {
                    slot = it
                    redraw()
                }, 10)
                put(button(R.string.add) { add(slot, WidgetOptions(spec)) }, 12)
            }, 14)
            redraw()
        }
    }

    private fun add(slot: Slot, options: WidgetOptions) {
        if (!PinnedReceiver.request(this, slot, options)) {
            Toast.makeText(this, R.string.add_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    // ---- on the home screen ----

    private fun placed(): View = with(ui) {
        page {
            header(R.string.tab_placed, R.string.placed_subtitle)
            val ids = Updater.ids(this@MainActivity)
            if (ids.isEmpty()) put(text(getString(R.string.placed_empty), 16f, R.color.text_dim), 40)
            val manager = AppWidgetManager.getInstance(this@MainActivity)
            val width = resources.displayMetrics.widthPixels - 2 * dp(20) - 2 * dp(12)
            for (id in ids) {
                val slot = Updater.slot(manager, id)
                val options = Updater.options(this@MainActivity, id)
                val preview = image()
                put(card(12) {
                    put(preview)
                    put(text("${getString(options.spec.kind.label)} · ${getString(options.spec.style.label)} · ${name(slot)}",
                        16f, weight = 500), 12)
                    put(button(R.string.edit) {
                        startActivity(Intent(this@MainActivity, EditActivity::class.java)
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    }, 12)
                }, 16)
                draw(preview) {
                    SizePreview.draw(this@MainActivity, slot, options, width, shared = Updater.shared(this@MainActivity))
                }
            }
        }
    }

    // ---- setup ----

    private fun setup(): View = with(ui) {
        page {
            header(R.string.tab_setup, R.string.setup_subtitle)

            section(R.string.section_access)
            put(card(4) {
                addView(row(getString(R.string.weather_place),
                    store.city.ifEmpty { getString(R.string.weather_place_missing) },
                    if (store.city.isEmpty()) R.color.accent else R.color.good) { askCity() })
                val here = this@MainActivity
                val counting = Steps.allowed(here)
                addView(row(getString(R.string.steps_access), when {
                    !Steps.hasSensor(here) -> getString(R.string.steps_no_sensor)
                    counting -> getString(R.string.steps_on, "%,d".format(Updater.shared(here).steps?.last() ?: 0))
                    else -> getString(R.string.steps_missing)
                }, if (!Steps.hasSensor(here)) R.color.text_dim else if (counting) R.color.good else R.color.accent) {
                    if (!Steps.allowed(here)) allowSteps()
                })
                addView(row(getString(R.string.step_goal), "%,d".format(store.stepGoal)) { askGoal() })
                addView(row(getString(R.string.background), getString(R.string.background_text)) {
                    open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                })
            }, 8)

            section(R.string.section_display)
            put(card(4) {
                addView(switchRow(R.string.use_fahrenheit, R.string.use_fahrenheit_text, store.fahrenheit) {
                    store.fahrenheit = it
                    redrawWidgets()
                })
                addView(switchRow(R.string.use_24h, R.string.use_24h_text, store.clock24) {
                    store.clock24 = it
                    redrawWidgets()
                })
            }, 8)

            section(R.string.section_taps)
            put(card(4) {
                for (target in TapTarget.entries) {
                    addView(row(getString(target.label), appName(store.tapApp(target))) { chooseApp(target) })
                }
            }, 8)

            section(R.string.section_app)
            put(card(4) {
                addView(row(getString(R.string.version, version()), update ?: getString(R.string.check_update),
                    if (newest > version()) R.color.accent else R.color.text_dim) {
                    if (newest > version()) open(Intent(Intent.ACTION_VIEW, Uri.parse(APK))) else checkUpdate()
                })
            }, 8)
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    /** Runs [work] off the main thread, then redraws the widgets and this page. */
    private fun background(work: () -> Unit) {
        thread {
            work()
            runOnUiThread { if (!isDestroyed && tab == TAB_SETUP) show(tab) }
        }
    }

    private fun redrawWidgets() = background { Updater.updateAll(applicationContext) }

    private fun askCity() {
        val field = ui.field(store.city, R.string.hint_city,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        AlertDialog.Builder(this)
            .setTitle(R.string.weather_place)
            .setView(FrameLayout(this).apply {
                setPadding(ui.dp(20), ui.dp(12), ui.dp(20), 0)
                addView(field)
            })
            .setPositiveButton(R.string.search_city) { _, _ ->
                val name = field.text.toString().trim()
                if (name.isNotEmpty()) findCity(name)
            }
            .setNeutralButton(R.string.use_location) { _, _ ->
                if (checkSelfPermission(LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
                else requestPermissions(arrayOf(LOCATION), ASK_LOCATION)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun say(text: Int) = runOnUiThread { Toast.makeText(this, text, Toast.LENGTH_LONG).show() }

    private fun findCity(name: String) {
        say(R.string.finding)
        background {
            runCatching { WeatherApi.findCity(name) }
                .onSuccess { if (it == null) say(R.string.city_not_found) else setPlace(it.name, it.latitude, it.longitude) }
                .onFailure { say(R.string.city_failed) }
        }
    }

    private fun setPlace(name: String, latitude: Double, longitude: Double) {
        store.setPlace(name, latitude, longitude)
        runCatching { store.weather = WeatherApi.fetch(latitude, longitude) }
        Updater.updateAll(applicationContext)
    }

    /** Asked once, here. Widgets keep using this place, so the app never needs your location in the background. */
    private fun locate() {
        val manager = getSystemService(LocationManager::class.java)
        val provider = manager.getProviders(true).let { on ->
            listOf("fused", LocationManager.NETWORK_PROVIDER).firstOrNull { it in on }
        } ?: return say(R.string.location_failed)
        say(R.string.finding)
        try {
            LocationManagerCompat.getCurrentLocation(manager, provider, null as CancellationSignal?, mainExecutorCompat()) { place ->
                if (place == null) say(R.string.location_failed) else background {
                    @Suppress("DEPRECATION")
                    val town = runCatching {
                        Geocoder(this, Locale.getDefault()).getFromLocation(place.latitude, place.longitude, 1)
                            ?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
                    }.getOrNull()
                    setPlace(town ?: getString(R.string.my_location), place.latitude, place.longitude)
                }
            }
        } catch (e: SecurityException) {
            say(R.string.location_failed)
        }
    }

    private fun mainExecutorCompat() = androidx.core.content.ContextCompat.getMainExecutor(this)

    private fun allowSteps() {
        // After two refusals Android no longer shows its question, only the app's settings can change it
        if (store.askedForSteps && !shouldShowRequestPermissionRationale(Manifest.permission.ACTIVITY_RECOGNITION)) {
            open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } else {
            store.askedForSteps = true
            requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), ASK_STEPS)
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        val granted = results.firstOrNull() == PackageManager.PERMISSION_GRANTED
        when (code) {
            ASK_LOCATION -> if (granted) locate() else say(R.string.location_failed)
            ASK_STEPS -> if (granted) readSteps()
        }
    }

    private fun readSteps() {
        if (Steps.allowed(this) && Steps.hasSensor(this)) background {
            Steps.refresh(applicationContext)
            Updater.updateAll(applicationContext)
        }
    }

    private fun askGoal() {
        val goals = listOf(4_000, 6_000, 8_000, 10_000, 12_000, 15_000, 20_000)
        AlertDialog.Builder(this).setTitle(R.string.step_goal)
            .setSingleChoiceItems(goals.map { "%,d".format(it) }.toTypedArray(), goals.indexOf(store.stepGoal)) { d, i ->
                store.stepGoal = goals[i]
                d.dismiss()
                redrawWidgets()
            }.show()
    }

    private fun appName(packageName: String?): String {
        if (packageName == null) return getString(R.string.phone_default)
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            getString(R.string.phone_default)
        }
    }

    private fun chooseApp(target: TapTarget) {
        thread {
            val apps = packageManager
                .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
                .distinctBy { it.second }.sortedBy { it.first.lowercase() }
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                val names = listOf(getString(R.string.phone_default)) + apps.map { it.first }
                AlertDialog.Builder(this).setTitle(target.label).setItems(names.toTypedArray()) { _, i ->
                    store.setTapApp(target, if (i == 0) null else apps[i - 1].second)
                    redrawWidgets()
                }.show()
            }
        }
    }

    private fun version(): Int = androidx.core.content.pm.PackageInfoCompat
        .getLongVersionCode(packageManager.getPackageInfo(packageName, 0)).toInt()

    private fun checkUpdate() {
        update = getString(R.string.checking)
        show(tab)
        background {
            update = try {
                // Releases are tagged build-12, where 12 is also the version
                newest = WeatherApi.get(RELEASE).getString("tag_name").substringAfter("build-").toInt()
                if (newest > version()) getString(R.string.update_ready, newest) else getString(R.string.up_to_date)
            } catch (e: Exception) {
                getString(R.string.update_failed)
            }
        }
    }

    companion object {
        const val EXTRA_TAB = "tab"
        const val TAB_WIDGETS = 0
        const val TAB_PLACED = 1
        const val TAB_SETUP = 2
        private const val ASK_LOCATION = 1
        private const val ASK_STEPS = 2
        private const val LOCATION = Manifest.permission.ACCESS_COARSE_LOCATION
        private const val RELEASE = "https://api.github.com/repos/Abhi-DBZ/Widgets/releases/latest"
        private const val APK = "https://github.com/Abhi-DBZ/Widgets/releases/latest/download/Widgets.apk"
    }
}
