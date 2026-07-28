package kr.tsl.companion

import android.graphics.Color
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity

/** Static debug reconstruction of the original pages/gauge/gauge Type2 layout. */
class GaugeActivity : AppCompatActivity() {
    private val liveHandler = Handler(Looper.getMainLooper())
    private val livePoll = object : Runnable {
        override fun run() {
            if (!isFinishing) {
                BleLink.requestGaugeInfo()
                liveHandler.postDelayed(this, 1000L)
            }
        }
    }
    private val sourceIconFont by lazy { Typeface.createFromAsset(assets, "iconfont.ttf") }
    private var leftBottomIndex = 0
    private var rightBottomIndex = 0
    private var renderedPreferenceState: String? = null

    /** Local-only preview data. It never opens BLE or emits a CAN frame. */
    private data class GaugeSignals(
        val turn: Int = 0,
        val autoPilot: Int = 0,
        val batteryHeat: Int = 0,
        val sport: Boolean = false,
        val speedLimit: Int = 0,
        val brakeLight: Boolean = false,
        val handsOn: Boolean = false,
        val door: Int = 0,
        val light: Int = 0,
        val frunkOpen: Boolean = false,
        val trunkOpen: Boolean = false
    )

    private val leftBottomStates = listOf(
        "누적 주행거리" to "0.0 km",
        "고도" to "0 m",
        "베이징 시간" to "00:00",
        "주행 시간" to "00:00",
        "자동 순환" to "0.0 km"
    )
    private val rightBottomStates = listOf(
        "배터리 잔량" to "100%",
        "남은 주행거리" to "0 km",
        "배터리 셀 전압" to "0.00 V",
        "구동 배터리 온도" to "0℃",
        "자동 순환" to "100%"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        renderFromSavedPreferences()
    }

    override fun onResume() {
        super.onResume()
        renderFromSavedPreferences()
        liveHandler.post(livePoll)
    }

    override fun onPause() {
        liveHandler.removeCallbacks(livePoll)
        super.onPause()
    }

    private fun renderFromSavedPreferences() {
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val savedLeftBottom = prefs.getInt("gauge_gaugeLeftBottom", 0).coerceIn(0, leftBottomStates.lastIndex)
        val savedRightBottom = prefs.getInt("gauge_gaugeRightBottom", 0).coerceIn(0, rightBottomStates.lastIndex)
        val savedBackground = prefs.getInt("gauge_gaugeAspectBackground", 0).coerceIn(0, 1)
        val savedAspect = prefs.getInt("gauge_gaugeAspect", 0).coerceIn(0, 2)
        val savedType = prefs.getInt("gauge_gaugeType", 0).coerceIn(0, 2)
        val turnSignalStyle = prefs.getInt("gauge_gaugeTurnSignalStyle", 0).coerceIn(0, 1)
        val showBrakeLight = prefs.getInt("gauge_gaugeBrakeLight", 0) == 0
        val showHandsOn = prefs.getInt("gauge_gaugeHandsOn", 0) == 0
        val showRainbow = prefs.getInt("gauge_gaugeRainbow", 0) == 1
        val showAir = prefs.getInt("gauge_gaugeAir", 0) == 0
        val live = prefs.getBoolean("gauge_live_valid", false)
        val signals = GaugeSignals(
            turn = if (live) prefs.getInt("gauge_live_turn", 0) else prefs.getInt("gauge_preview_turn", 0).coerceIn(0, 3),
            autoPilot = if (live) prefs.getInt("gauge_live_autopilot", 0) else prefs.getInt("gauge_preview_auto_pilot", 0).coerceIn(0, 2),
            batteryHeat = prefs.getInt("gauge_preview_battery_heat", 0).coerceIn(0, 2),
            sport = prefs.getBoolean("gauge_preview_sport", false),
            speedLimit = prefs.getInt("gauge_preview_speed_limit", 0).coerceIn(0, 999),
            brakeLight = prefs.getBoolean("gauge_preview_brake_light", false),
            handsOn = prefs.getBoolean("gauge_preview_hands_on", false),
            door = if (live) prefs.getInt("gauge_live_door", 0) else prefs.getInt("gauge_preview_door", 0).coerceIn(0, 15),
            light = if (live) prefs.getInt("gauge_live_light", 0) else prefs.getInt("gauge_preview_light", 0).coerceIn(0, 7),
            frunkOpen = if (live) prefs.getBoolean("gauge_live_frunk", false) else prefs.getBoolean("gauge_preview_frunk_open", false),
            trunkOpen = if (live) prefs.getBoolean("gauge_live_trunk", false) else prefs.getBoolean("gauge_preview_trunk_open", false)
        )
        val liveState = if (live) "${prefs.getInt("gauge_live_speed", 0)}:${prefs.getInt("gauge_live_gear", 0)}:${prefs.getInt("gauge_live_turn", 0)}:${prefs.getInt("gauge_live_door", 0)}:${prefs.getInt("gauge_live_light", 0)}:${prefs.getBoolean("gauge_live_frunk", false)}:${prefs.getBoolean("gauge_live_trunk", false)}" else "preview"
        val preferenceState = "$savedLeftBottom:$savedRightBottom:$savedBackground:$savedAspect:$savedType:$turnSignalStyle:$showBrakeLight:$showHandsOn:$showRainbow:$showAir:$liveState:$signals"
        if (preferenceState == renderedPreferenceState) return

        leftBottomIndex = savedLeftBottom
        rightBottomIndex = savedRightBottom
        renderedPreferenceState = preferenceState
        setContentView(makeGauge(savedBackground == 1, savedAspect == 2, savedType, turnSignalStyle, signals, showBrakeLight, showHandsOn, showRainbow, showAir))
    }

    private fun makeGauge(
        pureBlackBackground: Boolean,
        lightAppearance: Boolean,
        gaugeType: Int,
        turnSignalStyle: Int,
        signals: GaugeSignals,
        showBrakeLight: Boolean,
        showHandsOn: Boolean,
        showRainbow: Boolean,
        showAir: Boolean
    ) = FrameLayout(this).apply {
        // In the extracted WXML, Type2 starts with its own unconditional black
        // background. It must not inherit the normal textured/light-aspect shell.
        if (gaugeType == 2 || pureBlackBackground) {
            setBackgroundColor(Color.BLACK)
        } else if (lightAppearance) {
            setBackgroundColor(Color.WHITE)
        } else {
            background = BitmapDrawable(resources, BitmapFactory.decodeStream(assets.open("gauge-background.jpg"))).apply {
                gravity = Gravity.FILL
            }
        }

        addView(outlineButton("‹", 18).apply {
            setOnClickListener { finish() }
            layoutParams = frame(dp(46), dp(38), Gravity.TOP or Gravity.START, dp(38), dp(18))
        })
        addView(outlineButton("\uE60F", 15, useSourceIconFont = true).apply {
            setOnClickListener { startActivity(Intent(this@GaugeActivity, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, OriginalFeatureActivity.GAUGE)) }
            layoutParams = frame(dp(42), dp(36), Gravity.TOP or Gravity.START, dp(152), dp(24))
        })

        val panel = FrameLayout(this@GaugeActivity).apply {
            background = rounded(if (lightAppearance) Color.WHITE else Color.rgb(30, 30, 30), dp(26))
            layoutParams = frame(dp(660), dp(216), Gravity.CENTER)

            addView(info("앞 인버터", "0 kW", "후 인버터", "0 kW", true, lightAppearance).apply {
                layoutParams = frame(dp(216), dp(110), Gravity.TOP or Gravity.START, dp(38), dp(24))
            })
            addView(info("배터리", "100%", "주행 가능", "0 km", false, lightAppearance).apply {
                layoutParams = frame(dp(178), dp(110), Gravity.TOP or Gravity.END, dp(30), dp(24))
            })
            val leftState = leftBottomStates[leftBottomIndex]
            addView(info(leftState.first, leftState.second, "", "", true, lightAppearance).apply {
                setOnClickListener { cycleLowerInfo(this, true) }
                layoutParams = frame(dp(235), dp(96), Gravity.BOTTOM or Gravity.START, dp(28), dp(15))
            })
            val rightState = rightBottomStates[rightBottomIndex]
            addView(info(rightState.first, rightState.second, "", "", false, lightAppearance).apply {
                setOnClickListener { cycleLowerInfo(this, false) }
                layoutParams = frame(dp(180), dp(96), Gravity.BOTTOM or Gravity.END, dp(30), dp(15))
            })

            addView(label("◀", 28f, Color.rgb(13, 192, 13), Gravity.CENTER).apply {
                layoutParams = frame(dp(50), dp(56), Gravity.CENTER_VERTICAL or Gravity.START, dp(206), 0)
            })
            addView(label("▶", 28f, Color.rgb(13, 192, 13), Gravity.CENTER).apply {
                layoutParams = frame(dp(50), dp(56), Gravity.CENTER_VERTICAL or Gravity.END, dp(206), 0)
            })
            addView(label("0", 72f, if (lightAppearance) Color.rgb(30, 30, 30) else Color.WHITE, Gravity.CENTER).apply {
                layoutParams = frame(dp(190), dp(110), Gravity.CENTER, 0, dp(14))
            })
            addView(label("km/h", 14f, if (lightAppearance) Color.rgb(102, 102, 102) else Color.LTGRAY, Gravity.CENTER).apply {
                layoutParams = frame(dp(120), dp(32), Gravity.CENTER, 0, dp(64))
            })
            addView(label("P", 20f, Color.rgb(120, 190, 94), Gravity.CENTER).apply {
                // The original Type2 gauge keeps the active gear just above the lower range bar.
                // Keep it inside this clipped panel instead of letting the glyph fall below its edge.
                layoutParams = frame(dp(80), dp(34), Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, 0, dp(44))
            })
            addView(FrameLayout(this@GaugeActivity).apply {
                background = rounded(Color.BLACK, dp(4))
                layoutParams = frame(dp(280), dp(8), Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, 0, dp(28))
                addView(TextView(this@GaugeActivity).apply {
                    background = rounded(Color.rgb(120, 190, 94), dp(4))
                    layoutParams = FrameLayout.LayoutParams(dp(140), dp(8), Gravity.CENTER_HORIZONTAL)
                })
            })
        }
        when (gaugeType) {
            2 -> {
                addView(type2TelemetryChassis(showAir))
                addView(newGaugePanel(
                    showRainbow && signals.autoPilot in 1..2,
                    signals,
                    leftBottomStates[leftBottomIndex].second,
                    rightBottomStates[rightBottomIndex].second
                ))
                addTurnGlyphs(turnSignalStyle, signals)
            }
            1 -> {
                // Source gaugeType 1 keeps the speed-only layer while omitting
                // the Type0 vehicle-state layer and Type2 telemetry chassis.
                addView(simpleGaugePanel(lightAppearance))
                addTurnGlyphs(turnSignalStyle, signals)
            }
            else -> {
                // The extracted Type0 WXML does not have the Type2 telemetry
                // chassis. It lays the speed, gear, doors, lamps, and parked
                // controls directly over the gauge background.
                addType0SourceReadout(lightAppearance)
                addType0VehicleStateLayer(lightAppearance, signals)
                addTurnGlyphs(turnSignalStyle, signals)
            }
        }
        if (turnSignalStyle == 0) addTurnGradients(signals)
        if (signals.handsOn && showHandsOn) addHandsOnGradient(lightAppearance)
        if (signals.brakeLight && showBrakeLight) addBrakeLightGradient(lightAppearance)

    }

    /** Source `gaugeType == 1`: the speed layer without the Type0 information chassis. */
    private fun simpleGaugePanel(lightAppearance: Boolean) = FrameLayout(this).apply {
        val primary = if (lightAppearance) Color.rgb(55, 55, 55) else Color.rgb(221, 221, 221)
        val secondary = if (lightAppearance) Color.rgb(51, 51, 51) else Color.rgb(221, 221, 221)
        layoutParams = frame(dp(360), dp(220), Gravity.CENTER)
        addView(label("0", 112f, primary, Gravity.CENTER).apply {
            layoutParams = frame(dp(260), dp(142), Gravity.CENTER, 0, dp(10))
        })
        addView(label("KMH", 18f, secondary, Gravity.CENTER).apply {
            layoutParams = frame(dp(120), dp(34), Gravity.CENTER, 0, dp(88))
        })
        addView(label("P", 26f, getColor(R.color.colorSourceGreen), Gravity.CENTER).apply {
            layoutParams = frame(dp(64), dp(38), Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, 0, dp(14))
        })
    }

    /** Source Type0 central speed and bottom gear band, with no invented chassis. */
    private fun FrameLayout.addType0SourceReadout(lightAppearance: Boolean) {
        val primary = if (lightAppearance) Color.rgb(55, 55, 55) else Color.rgb(221, 221, 221)
        val muted = if (lightAppearance) Color.rgb(85, 85, 85) else Color.rgb(204, 204, 204)
        addView(label("0", 112f, primary, Gravity.CENTER).apply {
            layoutParams = frame(dp(280), dp(156), Gravity.CENTER, 0, dp(6))
        })
        addView(label("km/h", 16f, muted, Gravity.CENTER).apply {
            layoutParams = frame(dp(130), dp(34), Gravity.CENTER, 0, dp(84))
        })
        addView(LinearLayout(this@GaugeActivity).apply {
            gravity = Gravity.CENTER
            listOf("P", "R", "N", "D").forEachIndexed { index, gear ->
                val active = index == 0
                addView(label(gear, if (active) 28f else 18f, if (active) getColor(R.color.colorSourceGreen) else muted, Gravity.CENTER).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(44))
                })
            }
            layoutParams = frame(FrameLayout.LayoutParams.WRAP_CONTENT, dp(48), Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, 0, dp(24))
        })
        addView(label("0 %", 22f, if (lightAppearance) Color.rgb(85, 85, 85) else getColor(R.color.colorSourceGreen), Gravity.CENTER).apply {
            layoutParams = frame(dp(120), dp(40), Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, 0, dp(70))
        })
        // The Type0 WXML prints the two zero motor values with lowercase `kw`.
        addView(label("0 kw   0 kw", 16f, muted, Gravity.CENTER).apply {
            layoutParams = frame(dp(240), dp(36), Gravity.CENTER_HORIZONTAL or Gravity.TOP, 0, dp(36))
        })
    }

    /**
     * Source Type0 does not reduce the vehicle state to text: it uses the
     * bundled iconfont for all four doors, lamp state, and front/rear cargo
     * controls. With the static zero-data preview, every state is inactive.
     */
    private fun FrameLayout.addType0VehicleStateLayer(lightAppearance: Boolean, signals: GaugeSignals) {
        val inactive = getColor(R.color.colorGaugeInactive)
        val control = if (lightAppearance) getColor(R.color.colorSourceSecondary) else inactive
        fun glyph(codePoint: Char, size: Float, gravity: Int, horizontal: Int = 0, vertical: Int = 0, color: Int = inactive) {
            addView(label(codePoint.toString(), size, color, Gravity.CENTER).apply {
                typeface = sourceIconFont
                layoutParams = frame(dp(54), dp(54), gravity, dp(horizontal), dp(vertical))
            })
        }
        fun topGlyph(codePoint: Char, size: Float, left: Int, top: Int, color: Int = control) {
            addView(label(codePoint.toString(), size, color, Gravity.CENTER).apply {
                typeface = sourceIconFont
                layoutParams = FrameLayout.LayoutParams(dp(36), dp(42)).apply {
                    leftMargin = dp(left)
                    topMargin = dp(top)
                }
            })
        }

        // pages/gauge/gauge.wxml: zhujiashichemen, fujiashichemen,
        // zuocehoupaichemen, youcehoupaichemen. The source keeps them visible
        // in their inactive #999 state when no door bit is set.
        val doorOpen = getColor(R.color.colorGaugeDoorOpen)
        glyph('\uE6B1', 42f, Gravity.TOP or Gravity.START, 22, 48, if (signals.door and 1 != 0) doorOpen else inactive)
        glyph('\uE6BF', 42f, Gravity.TOP or Gravity.END, 22, 48, if (signals.door and 4 != 0) doorOpen else inactive)
        glyph('\uE69F', 42f, Gravity.BOTTOM or Gravity.START, 22, 48, if (signals.door and 2 != 0) doorOpen else inactive)
        glyph('\uE69E', 42f, Gravity.BOTTOM or Gravity.END, 22, 48, if (signals.door and 8 != 0) doorOpen else inactive)

        // The same source block keeps width/low/high-beam and AP-direction
        // symbols around the central speed readout. Zero-data preview makes
        // these inactive rather than inventing an illuminated state.
        val lamp = getColor(R.color.colorGaugeLamp)
        val highBeam = getColor(R.color.colorGaugeHighBeam)
        val apColor = when (signals.autoPilot) {
            2 -> highBeam
            1 -> lamp
            else -> control
        }
        topGlyph('\uE7DC', 34f, 385, 12, if (signals.light and 4 != 0) lamp else control)
        topGlyph('\uE60D', 30f, 424, 12, if (signals.light and 2 != 0) lamp else control)
        topGlyph('\uE608', 30f, 462, 12, if (signals.light and 1 != 0) highBeam else control)
        topGlyph('\uE65E', 30f, 500, 16, apColor)

        // Source controlBtn glyphs appear while stationary (`speed == 0`).
        glyph('\uE668', 34f, Gravity.BOTTOM or Gravity.START, 57, 29, if (signals.frunkOpen) doorOpen else control)
        glyph('\uE65F', 34f, Gravity.BOTTOM or Gravity.END, 55, 28, if (signals.trunkOpen) doorOpen else control)
    }

    /** Style 0 is the source's 15%-wide background gradient, not a fixed arrow glyph. */
    private fun FrameLayout.addTurnGradients(signals: GaugeSignals) {
        val green = getColor(R.color.colorGaugeTurnGradient)
        if (signals.turn and 1 != 0) addView(FrameLayout(this@GaugeActivity).apply {
            background = GradientDrawable(GradientDrawable.Orientation.RIGHT_LEFT, intArrayOf(Color.TRANSPARENT, green))
            layoutParams = frame(dp(180), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.START)
        })
        if (signals.turn and 2 != 0) addView(FrameLayout(this@GaugeActivity).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.TRANSPARENT, green))
            layoutParams = frame(dp(180), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.END)
        })
    }

    /** Source handsOn0/handsOn1: blue top wash, shown only when the decoded signal and setting permit it. */
    private fun FrameLayout.addHandsOnGradient(lightAppearance: Boolean) {
        val blue = getColor(if (lightAppearance) R.color.colorGaugeHandsOnLight else R.color.colorGaugeHandsOnDark)
        addView(FrameLayout(this@GaugeActivity).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(blue, Color.TRANSPARENT))
            alpha = 0.8f
            layoutParams = frame(FrameLayout.LayoutParams.MATCH_PARENT, dp(128), Gravity.TOP)
        })
    }

    /** Source brakeLight0/brakeLight1: a red bottom strip, never shown for the zero-data default. */
    private fun FrameLayout.addBrakeLightGradient(lightAppearance: Boolean) {
        val red = getColor(R.color.colorGaugeBrake)
        addView(FrameLayout(this@GaugeActivity).apply {
            background = GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(red, Color.TRANSPARENT))
            alpha = if (lightAppearance) 0.3f else 0.5f
            layoutParams = frame(FrameLayout.LayoutParams.MATCH_PARENT, dp(36), Gravity.BOTTOM)
        })
    }

    /** Style 1 uses the source font's e86c/e86b turn-indicator glyphs. */
    private fun FrameLayout.addTurnGlyphs(turnSignalStyle: Int, signals: GaugeSignals) {
        if (turnSignalStyle != 1) return
        val arrowColor = getColor(R.color.colorGaugeTurn)
        if (signals.turn and 1 != 0) addView(label("\uE86C", 38f, arrowColor, Gravity.CENTER).apply {
            typeface = sourceIconFont
            layoutParams = frame(dp(64), dp(64), Gravity.CENTER_VERTICAL or Gravity.START, dp(12), 0)
        })
        if (signals.turn and 2 != 0) addView(label("\uE86B", 38f, arrowColor, Gravity.CENTER).apply {
            typeface = sourceIconFont
            layoutParams = frame(dp(64), dp(64), Gravity.CENTER_VERTICAL or Gravity.END, dp(12), 0)
        })
    }

    /** `gaugeType == 2` is the source WXML's separate circular Type2 gauge. */
    private fun type2TelemetryChassis(showAir: Boolean) = FrameLayout(this).apply {
        background = rounded(getColor(R.color.colorGaugeType2Panel), dp(26))
        layoutParams = frame(dp(660), dp(216), Gravity.CENTER)

        addView(telemetryBlock("모터 출력 KW", "0", "0", "앞", "뒤").apply {
            layoutParams = frame(dp(216), dp(96), Gravity.TOP or Gravity.START, dp(24), dp(20))
        })
        val lowerLeft = if (showAir) {
            arrayOf("공조", "0", "0", "전력 W", "회전수 RPM")
        } else {
            arrayOf("구동 배터리", "0.00", "0", "셀", "온도")
        }
        addView(telemetryBlock(lowerLeft[0], lowerLeft[1], lowerLeft[2], lowerLeft[3], lowerLeft[4]).apply {
            layoutParams = frame(dp(216), dp(96), Gravity.BOTTOM or Gravity.START, dp(24), dp(20))
        })
        addView(telemetryBlock("남은", "0", "100", "주행거리", "전력량").apply {
            layoutParams = frame(dp(180), dp(96), Gravity.TOP or Gravity.END, dp(24), dp(20))
        })
        addView(telemetryBlock("온도 ℃", "0.0", "0.0", "실외", "실내").apply {
            layoutParams = frame(dp(180), dp(96), Gravity.BOTTOM or Gravity.END, dp(24), dp(20))
        })
        addView(FrameLayout(this@GaugeActivity).apply {
            setBackgroundColor(getColor(R.color.colorGaugeTelemetryDivider))
            layoutParams = frame(dp(198), dp(1), Gravity.CENTER_VERTICAL or Gravity.START, dp(24), 0)
        })
        addView(FrameLayout(this@GaugeActivity).apply {
            setBackgroundColor(getColor(R.color.colorGaugeTelemetryDivider))
            layoutParams = frame(dp(198), dp(1), Gravity.CENTER_VERTICAL or Gravity.END, dp(24), 0)
        })
    }

    /** Source Type2 uses one label, two values, and captions beneath each value. */
    private fun telemetryBlock(
        title: String,
        firstValue: String,
        secondValue: String,
        firstCaption: String,
        secondCaption: String
    ) = FrameLayout(this).apply {
        // Both source telemetry blocks lay their labels out from their own
        // left edge, including the blocks anchored on the right side.
        val side = Gravity.START
        val valueColor = getColor(R.color.colorGaugeTelemetryText)
        val mutedColor = getColor(R.color.colorSourceHint)
        addView(label(title, 13f, mutedColor, side).apply {
            layoutParams = frame(FrameLayout.LayoutParams.MATCH_PARENT, dp(24), Gravity.TOP or side)
        })
        addView(label(firstValue, 20f, valueColor, side).apply {
            // Source: top:1.5em; left:0.1em.
            layoutParams = frame(dp(72), dp(30), Gravity.TOP or side, dp(2), dp(24))
        })
        addView(label(secondValue, 20f, valueColor, side).apply {
            // Source: top:1.5em; left:4.5em.
            layoutParams = frame(dp(72), dp(30), Gravity.TOP or side, dp(72), dp(24))
        })
        addView(label(firstCaption, 11f, mutedColor, side).apply {
            // Source: top:2.8em; left:0.1em.
            layoutParams = frame(dp(72), dp(18), Gravity.TOP or side, dp(2), dp(45))
        })
        addView(label(secondCaption, 11f, mutedColor, side).apply {
            // Source: top:2.8em; left:4.5em.
            layoutParams = frame(dp(72), dp(18), Gravity.TOP or side, dp(72), dp(45))
        })
    }

    private fun newGaugePanel(
        rainbowRoad: Boolean,
        signals: GaugeSignals,
        leftBottomValue: String,
        rightBottomValue: String
    ) = FrameLayout(this).apply {
        val border = when {
            signals.autoPilot in 1..2 -> getColor(R.color.colorGaugeAutopilotBlue)
            signals.sport -> getColor(R.color.colorGaugeSport)
            else -> getColor(R.color.colorGaugeType2Border)
        }
        background = GradientDrawable().apply {
            setColor(getColor(R.color.colorSourceGauge))
            cornerRadius = dp(120).toFloat()
            setStroke(dp(4), border)
        }
        // The source's type2_BG2 is overflow:hidden with a 50% radius. Keep
        // the local AP-rainbow preview inside that same circular boundary.
        clipToOutline = true
        layoutParams = frame(dp(240), dp(240), Gravity.CENTER)
        if (rainbowRoad) addView(FrameLayout(this@GaugeActivity).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(
                    getColor(R.color.colorGaugeRainbowRed),
                    getColor(R.color.colorGaugeRainbowYellow),
                    getColor(R.color.colorGaugeRainbowGreen),
                    getColor(R.color.colorGaugeAutopilotBlue),
                    getColor(R.color.colorGaugeRainbowMagenta)
                )
            )
            alpha = 0.8f
            layoutParams = frame(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER)
        })
        // WXML's `light` row is always present: a battery-heat disc followed
        // by an AP-direction disc, even when both source states are inactive.
        val heatColor = when (signals.batteryHeat) {
            1 -> getColor(R.color.colorGaugeType2Border)
            2 -> getColor(R.color.colorGaugeSport)
            else -> getColor(R.color.colorGaugeType2Idle)
        }
        addView(type2StatusDisc('\uE632', 22f, heatColor, dp(31)))
        val autopilotColor = when (signals.autoPilot) {
            1 -> getColor(R.color.colorGaugeAutopilotBlue)
            2 -> getColor(R.color.colorGaugeType2Border)
            else -> getColor(R.color.colorGaugeType2Idle)
        }
        addView(type2StatusDisc('\uE65E', 30f, autopilotColor, dp(95)))
        // `fusedSpeedLimit0` has no visibility gate in the source WXML. The
        // circle is intentionally clipped by type2_BG2 at the right edge.
        addView(type2SpeedLimitDisc(signals.speedLimit))
        val primary = getColor(R.color.colorWhite)
        addView(LinearLayout(this@GaugeActivity).apply {
            gravity = Gravity.CENTER
            listOf("P", "R", "N", "D").forEachIndexed { index, gear ->
                addView(label(gear, 16f, if (index == 0) primary else Color.rgb(51, 51, 51), Gravity.CENTER).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(28))
                })
            }
            layoutParams = frame(FrameLayout.LayoutParams.WRAP_CONTENT, dp(30), Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, dp(30))
        })
        // Type2 WXML: LeftBottom and RightBottom use the selected display
        // values at left/right:3.5em and bottom:0.7em inside type2_BG2.
        val lowerText = getColor(R.color.colorGaugeType2LowerText)
        addView(label(leftBottomValue, 18f, lowerText, Gravity.START or Gravity.CENTER_VERTICAL).apply {
            layoutParams = frame(dp(84), dp(30), Gravity.BOTTOM or Gravity.START, dp(56), dp(11))
        })
        addView(label(rightBottomValue, 18f, lowerText, Gravity.END or Gravity.CENTER_VERTICAL).apply {
            layoutParams = frame(dp(84), dp(30), Gravity.BOTTOM or Gravity.END, dp(56), dp(11))
        })
        addView(label("0", 72f, primary, Gravity.CENTER).apply {
            layoutParams = frame(dp(160), dp(100), Gravity.CENTER, 0, dp(10))
        })
        addView(label("KMH", 14f, Color.rgb(51, 51, 51), Gravity.CENTER).apply {
            layoutParams = frame(dp(120), dp(30), Gravity.CENTER, 0, dp(64))
        })
        addView(FrameLayout(this@GaugeActivity).apply {
            background = rounded(Color.BLACK, dp(4))
            layoutParams = frame(dp(120), dp(8), Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM, 0, dp(19))
        })
    }

    /** Exact Type2 `light` status-disc family from the decoded gauge WXML. */
    private fun type2StatusDisc(icon: Char, iconSize: Float, backgroundColor: Int, left: Int) = FrameLayout(this).apply {
        background = rounded(backgroundColor, dp(25))
        layoutParams = FrameLayout.LayoutParams(dp(50), dp(50)).apply {
            leftMargin = left
            topMargin = dp(6)
        }
        addView(label(icon.toString(), iconSize, getColor(R.color.colorGaugeType2Icon), Gravity.CENTER).apply {
            typeface = sourceIconFont
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
    }

    private fun type2SpeedLimitDisc(speedLimit: Int) = FrameLayout(this).apply {
        background = GradientDrawable().apply {
            setColor(getColor(R.color.colorGaugeType2Icon))
            cornerRadius = dp(23).toFloat()
            setStroke(dp(4), getColor(R.color.colorGaugeSpeedLimitBorder))
        }
        layoutParams = FrameLayout.LayoutParams(dp(45), dp(45)).apply {
            leftMargin = dp(204)
            topMargin = dp(6)
        }
        addView(label(speedLimit.toString(), if (speedLimit > 99) 18f else 21f, getColor(R.color.colorGaugeSpeedLimitText), Gravity.CENTER).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        })
    }

    private fun info(first: String, firstValue: String, second: String, secondValue: String, left: Boolean, lightAppearance: Boolean) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = if (left) Gravity.START else Gravity.END
        addView(label(first, 13f, Color.rgb(119, 119, 119), if (left) Gravity.START else Gravity.END))
        val valueColor = if (lightAppearance) Color.rgb(30, 30, 30) else Color.rgb(253, 253, 253)
        addView(label(firstValue, 17f, valueColor, if (left) Gravity.START else Gravity.END))
        addView(label(second, 13f, Color.rgb(119, 119, 119), if (left) Gravity.START else Gravity.END).apply { setPadding(0, dp(6), 0, 0) })
        addView(label(secondValue, 15f, valueColor, if (left) Gravity.START else Gravity.END))
    }

    /** Original gauge lower panels cycle through five source states. */
    private fun cycleLowerInfo(panel: LinearLayout, left: Boolean) {
        val states = if (left) leftBottomStates else rightBottomStates
        val next = if (left) {
            leftBottomIndex = (leftBottomIndex + 1) % states.size
            leftBottomIndex
        } else {
            rightBottomIndex = (rightBottomIndex + 1) % states.size
            rightBottomIndex
        }
        val (name, value) = states[next]
        (panel.getChildAt(0) as TextView).text = name
        (panel.getChildAt(1) as TextView).text = value
        (panel.getChildAt(2) as TextView).text = if (next == states.lastIndex) "자동 순환" else ""
        (panel.getChildAt(3) as TextView).text = ""
        Toast.makeText(this, "$name 표시", Toast.LENGTH_SHORT).show()
    }

    private fun outlineButton(text: String, size: Int, useSourceIconFont: Boolean = false) = label(text, size.toFloat(), Color.rgb(102, 102, 102), Gravity.CENTER).apply {
        if (useSourceIconFont) typeface = sourceIconFont
        background = GradientDrawable().apply { setColor(Color.TRANSPARENT); setStroke(dp(1), Color.rgb(102, 102, 102)); cornerRadius = dp(5).toFloat() }
    }

    private fun label(text: String, size: Float, color: Int, gravity: Int) = TextView(this).apply {
        this.text = text; textSize = size; setTextColor(color); this.gravity = gravity
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.toFloat() }
    private fun frame(width: Int, height: Int, gravity: Int, horizontal: Int = 0, vertical: Int = 0) = FrameLayout.LayoutParams(width, height, gravity).apply {
        if (gravity and Gravity.END == Gravity.END) rightMargin = horizontal else leftMargin = horizontal
        if (gravity and Gravity.BOTTOM == Gravity.BOTTOM) bottomMargin = vertical else topMargin = vertical
    }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
