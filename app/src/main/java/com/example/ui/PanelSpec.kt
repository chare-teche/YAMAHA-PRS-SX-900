package com.example.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import org.json.JSONObject

/** One light (LED) of a panel button. Numbers are pixels of panel_ui.png. */
data class LedSpec(
    val cx: Float, val cy: Float, val w: Float, val h: Float,
    val color: Color,
    /** true = this light is painted (switched on) inside panel_ui.png and must be covered. */
    val baked: Boolean
)

/** One touch area of the panel picture (a button, knob, dial or the LCD). Numbers are pixels of panel_ui.png. */
data class Hotspot(
    val id: String,
    val label: String,
    val cx: Float, val cy: Float, val w: Float, val h: Float,
    val kind: String,
    val action: String,
    val stepPx: Float,
    val led: LedSpec?
) {
    /** True for the bottom strip (Intro ... Pads). */
    val isStrip: Boolean get() = cy > 350f
}

data class PanelSpec(val width: Float, val height: Float, val hotspots: List<Hotspot>)

/** Reads assets/panel_hotspots.json. To move a button you only edit that file, no Kotlin. */
object PanelSpecLoader {
    fun load(ctx: Context): PanelSpec {
        return try {
            val text = ctx.assets.open("panel_hotspots.json").bufferedReader().use { it.readText() }
            val root = JSONObject(text)
            val arr = root.getJSONArray("hotspots")
            val list = ArrayList<Hotspot>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                var led: LedSpec? = null
                val l = o.optJSONObject("led")
                if (l != null) {
                    led = LedSpec(
                        cx = l.getDouble("cx").toFloat(), cy = l.getDouble("cy").toFloat(),
                        w = l.getDouble("w").toFloat(), h = l.getDouble("h").toFloat(),
                        color = Color(android.graphics.Color.parseColor(l.getString("color"))),
                        baked = l.optBoolean("bakedLitInPicture", false)
                    )
                }
                list.add(
                    Hotspot(
                        id = o.getString("id"), label = o.optString("label", ""),
                        cx = o.getDouble("cx").toFloat(), cy = o.getDouble("cy").toFloat(),
                        w = o.getDouble("w").toFloat(), h = o.getDouble("h").toFloat(),
                        kind = o.optString("kind", "button"), action = o.optString("action", ""),
                        stepPx = o.optDouble("stepPx", 14.0).toFloat(), led = led
                    )
                )
            }
            PanelSpec(root.optDouble("imageWidth", 1780.0).toFloat(), root.optDouble("imageHeight", 421.0).toFloat(), list)
        } catch (e: Exception) {
            PanelSpec(1780f, 421f, emptyList())
        }
    }
}
