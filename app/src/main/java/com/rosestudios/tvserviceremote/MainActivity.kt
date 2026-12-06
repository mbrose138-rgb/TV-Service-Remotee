package com.rosestudios.tvserviceremote

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private lateinit var ir: IrSender
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val allButtons = mutableListOf<Button>()

    @Volatile
    private var busy = false
    private var gapMs = DEFAULT_GAP_MS
    private var framesPerPress = DEFAULT_FRAMES

    @Volatile
    private var holding = false

    /** Keys that keep repeating while held, like on a real remote. */
    private val repeatKeys = setOf(
        SamsungKeys.UP, SamsungKeys.DOWN, SamsungKeys.LEFT, SamsungKeys.RIGHT,
        SamsungKeys.VOL_UP, SamsungKeys.VOL_DOWN, SamsungKeys.CH_UP, SamsungKeys.CH_DOWN
    )

    private val noIrMessage =
        "This phone has no IR blaster, so it can't send TV remote signals. " +
            "You need a phone with an IR transmitter (many Xiaomi, Redmi, POCO, Huawei and Honor phones have one)."

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ir = IrSender(this)
        val prefs = getPreferences(Context.MODE_PRIVATE)
        gapMs = prefs.getInt(PREF_GAP, DEFAULT_GAP_MS)
        framesPerPress = prefs.getInt(PREF_FRAMES, DEFAULT_FRAMES).coerceIn(1, IrSender.MAX_FRAMES)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.WHITE)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }
        scroll.addView(root)
        setContentView(scroll)

        addText("TV Service Remote", 24f, bold = true, color = "#202124")
        addText("For Samsung TVs such as the UE40D5003BW. Point the top of the phone at the TV.", 14f, color = "#5F6368", top = dp(4))

        status = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#174EA6"))
            background = rounded("#E8F0FE")
            setPadding(dp(14), dp(12), dp(14), dp(12))
            text = if (ir.available) "Ready." else noIrMessage
        }
        root.addView(status, fullWidth(dp(14)))

        // ---- One-tap sequences ----
        addSection("One-tap sequences")
        addText(
            "Turn the TV off with a remote first so it's in standby (red light on), then tap one button and keep the phone pointed at the TV until it says done.",
            14f, color = "#5F6368", top = dp(2)
        )
        addSequence(
            "Open service menu (UK/EU)",
            listOf(SamsungKeys.INFO, SamsungKeys.MENU, SamsungKeys.MUTE, SamsungKeys.POWER)
        )
        addSequence(
            "Open service menu (US models)",
            listOf(SamsungKeys.MUTE, SamsungKeys.K1, SamsungKeys.K8, SamsungKeys.K2, SamsungKeys.POWER)
        )
        addSequence(
            "Reset PIN to 0000",
            listOf(SamsungKeys.MUTE, SamsungKeys.K8, SamsungKeys.K2, SamsungKeys.K4, SamsungKeys.POWER)
        )

        val gapLabel = addText(gapText(), 14f, color = "#202124", top = dp(16))
        val seek = SeekBar(this).apply {
            max = MAX_GAP_MS - MIN_GAP_MS
            progress = gapMs - MIN_GAP_MS
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    gapMs = p + MIN_GAP_MS
                    gapLabel.text = gapText()
                }

                override fun onStartTrackingTouch(s: SeekBar?) {}

                override fun onStopTrackingTouch(s: SeekBar?) {
                    getPreferences(Context.MODE_PRIVATE).edit().putInt(PREF_GAP, gapMs).apply()
                }
            })
        }
        root.addView(seek, fullWidth(dp(4)))
        addText("If the TV turns on normally instead of opening the menu, make the gap shorter.", 13f, color = "#5F6368", top = dp(2))

        val framesLabel = addText(framesText(), 14f, color = "#202124", top = dp(16))
        val framesSeek = SeekBar(this).apply {
            max = IrSender.MAX_FRAMES - 1
            progress = framesPerPress - 1
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    framesPerPress = p + 1
                    framesLabel.text = framesText()
                }

                override fun onStartTrackingTouch(s: SeekBar?) {}

                override fun onStopTrackingTouch(s: SeekBar?) {
                    getPreferences(Context.MODE_PRIVATE).edit().putInt(PREF_FRAMES, framesPerPress).apply()
                }
            })
        }
        root.addView(framesSeek, fullWidth(dp(4)))
        addText("A real Samsung remote sends each code at least twice. Hold the arrows, volume or channel keys to repeat.", 13f, color = "#5F6368", top = dp(2))

        // ---- Full remote ----
        addSection("Remote")
        addRow(SamsungKeys.POWER, SamsungKeys.SOURCE, SamsungKeys.MUTE)
        addRow(SamsungKeys.MENU, SamsungKeys.INFO, SamsungKeys.EXIT)
        addRow(null, SamsungKeys.UP, null)
        addRow(SamsungKeys.LEFT, SamsungKeys.OK, SamsungKeys.RIGHT)
        addRow(SamsungKeys.RETURN, SamsungKeys.DOWN, null)
        addRow(SamsungKeys.VOL_DOWN, SamsungKeys.VOL_UP, null)
        addRow(SamsungKeys.CH_DOWN, SamsungKeys.CH_UP, null)
        addRow(SamsungKeys.K1, SamsungKeys.K2, SamsungKeys.K3)
        addRow(SamsungKeys.K4, SamsungKeys.K5, SamsungKeys.K6)
        addRow(SamsungKeys.K7, SamsungKeys.K8, SamsungKeys.K9)
        addRow(null, SamsungKeys.K0, null)

        val footer = addText("RoseStudios · v1.1", 12f, color = "#9AA0A6", top = dp(20))
        footer.gravity = Gravity.CENTER_HORIZONTAL
    }

    override fun onDestroy() {
        holding = false
        worker.shutdownNow()
        super.onDestroy()
    }

    // ---------- sending ----------

    private fun sendOne(key: Key) {
        if (busy) return
        if (!ir.available) {
            status.text = noIrMessage
            return
        }
        worker.execute {
            val ok = ir.send(key.code, framesPerPress)
            runOnUiThread {
                status.text = if (ok) "Sent ${key.label}" else "Couldn't send ${key.label}."
            }
        }
    }

    private fun runSequence(title: String, keys: List<Key>) {
        if (busy) return
        if (!ir.available) {
            status.text = noIrMessage
            return
        }
        busy = true
        setButtonsEnabled(false)
        val gap = gapMs.toLong()
        val frames = framesPerPress
        worker.execute {
            var failed: Key? = null
            try {
                for ((i, k) in keys.withIndex()) {
                    runOnUiThread { status.text = "$title\nSending ${k.label} (${i + 1} of ${keys.size})…" }
                    if (!ir.send(k.code, frames)) {
                        failed = k
                        break
                    }
                    if (i < keys.lastIndex) Thread.sleep(gap)
                }
            } catch (e: InterruptedException) {
                return@execute
            }
            val f = failed
            runOnUiThread {
                status.text = if (f == null) {
                    "$title: done.\nIf nothing happened, put the TV back in standby and try again, or change the gap below."
                } else {
                    "Couldn't send ${f.label}. Stopped."
                }
                busy = false
                setButtonsEnabled(true)
            }
        }
    }

    /** Press-and-hold: one normal press, then a frame every 108 ms until released. */
    private fun startHold(key: Key) {
        if (busy) return
        if (!ir.available) {
            status.text = noIrMessage
            return
        }
        holding = true
        val frames = framesPerPress
        val holdGapMs = (IrSender.frameGapUs(IrSender.ADDRESS, key.code) / 1000).toLong()
        worker.execute {
            try {
                val ok = ir.send(key.code, frames)
                runOnUiThread { status.text = if (ok) "Sent ${key.label}" else "Couldn't send ${key.label}." }
                if (!ok) return@execute
                Thread.sleep(HOLD_DELAY_MS)
                var count = 0
                while (holding) {
                    if (!ir.send(key.code, 1)) break
                    count++
                    Thread.sleep(holdGapMs)
                }
                if (count > 0) {
                    runOnUiThread { status.text = "Held ${key.label}" }
                }
            } catch (e: InterruptedException) {
                // activity closing
            }
        }
    }

    private fun stopHold() {
        holding = false
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        for (b in allButtons) {
            b.isEnabled = enabled
            b.alpha = if (enabled) 1f else 0.5f
        }
    }

    // ---------- UI helpers ----------

    private fun gapText() = "Gap between key presses: $gapMs ms"

    private fun framesText() =
        "Signal repeats per press: $framesPerPress" + if (framesPerPress == DEFAULT_FRAMES) " (like a real Samsung remote)" else ""

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun rounded(color: String): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(color))
        cornerRadius = dp(14).toFloat()
    }

    private fun fullWidth(top: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = top }

    private fun addText(text: String, size: Float, bold: Boolean = false, color: String, top: Int = 0): TextView {
        val tv = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.parseColor(color))
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
        root.addView(tv, fullWidth(top))
        return tv
    }

    private fun addSection(title: String) {
        addText(title, 18f, bold = true, color = "#202124", top = dp(24))
    }

    private fun addSequence(title: String, keys: List<Key>) {
        val b = Button(this).apply {
            isAllCaps = false
            text = title + "\n" + keys.joinToString(" → ") { it.label.uppercase() }
            textSize = 16f
            setTextColor(Color.WHITE)
            background = rounded("#1A73E8")
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setOnClickListener { v ->
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                runSequence(title, keys)
            }
        }
        allButtons.add(b)
        root.addView(b, fullWidth(dp(10)))
    }

    private fun addRow(vararg keys: Key?) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (k in keys) {
            val cell: View = if (k == null) {
                View(this)
            } else {
                Button(this).apply {
                    isAllCaps = false
                    text = k.label
                    textSize = 15f
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    setPadding(0, 0, 0, 0)
                    if (k == SamsungKeys.POWER) {
                        background = rounded("#D93025")
                        setTextColor(Color.WHITE)
                    } else {
                        background = rounded("#F1F3F4")
                        setTextColor(Color.parseColor("#202124"))
                    }
                    if (k in repeatKeys) {
                        setOnTouchListener { v, ev ->
                            when (ev.actionMasked) {
                                MotionEvent.ACTION_DOWN -> {
                                    if (v.isEnabled) {
                                        v.isPressed = true
                                        v.alpha = 0.7f
                                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                                        startHold(k)
                                    }
                                    true
                                }
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                    v.isPressed = false
                                    if (v.isEnabled) v.alpha = 1f
                                    stopHold()
                                    true
                                }
                                else -> true
                            }
                        }
                    } else {
                        setOnClickListener { v ->
                            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            sendOne(k)
                        }
                    }
                }.also { allButtons.add(it) }
            }
            val p = LinearLayout.LayoutParams(0, dp(52), 1f).apply {
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            row.addView(cell, p)
        }
        root.addView(row, fullWidth(0))
    }

    companion object {
        private const val PREF_GAP = "gap_ms"
        private const val DEFAULT_GAP_MS = 400
        private const val MIN_GAP_MS = 150
        private const val MAX_GAP_MS = 1500
        private const val PREF_FRAMES = "frames_per_press"
        private const val DEFAULT_FRAMES = 2
        private const val HOLD_DELAY_MS = 400L
    }
}
