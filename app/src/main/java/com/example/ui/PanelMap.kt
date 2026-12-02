package com.example.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

data class PanelHitArea(
    val id: String,
    val number: Int,
    val label: String,
    val action: String,
    val anchorX: Int,
    val anchorY: Int,
    val centerXPercent: Float,
    val centerYPercent: Float,
    val widthPercent: Float,
    val heightPercent: Float
)

val LocalPanelMap = staticCompositionLocalOf<PanelMapState> {
    error("Panel map state is not provided")
}

class PanelMapState private constructor(
    val imageWidth: Int,
    val imageHeight: Int,
    initialAreas: List<PanelHitArea>
) {
    val areas = mutableStateMapOf<String, PanelHitArea>().apply {
        initialAreas.forEach { put(it.id, it) }
    }

    private val anchors = initialAreas.associate { (it.anchorX to it.anchorY) to it.id }

    var isCalibrating by mutableStateOf(false)
        private set

    fun areaAtAnchor(x: Int, y: Int): PanelHitArea =
        areas[anchors[x to y]] ?: error("Missing panel map entry for anchor ($x, $y)")

    fun area(id: String): PanelHitArea =
        areas[id] ?: error("Missing panel map entry '$id'")

    fun toggleCalibration() {
        isCalibrating = !isCalibrating
    }

    fun moveOrResize(id: String, deltaXPercent: Float, deltaYPercent: Float, resize: Boolean) {
        val current = area(id)
        val width = if (resize) (current.widthPercent + deltaXPercent).coerceIn(0.5f, 100f) else current.widthPercent
        val height = if (resize) (current.heightPercent + deltaYPercent).coerceIn(0.5f, 100f) else current.heightPercent
        val centerX = current.centerXPercent + if (resize) deltaXPercent / 2f else deltaXPercent
        val centerY = current.centerYPercent + if (resize) deltaYPercent / 2f else deltaYPercent
        areas[id] = current.copy(
            centerXPercent = centerX.coerceIn(width / 2f, 100f - width / 2f),
            centerYPercent = centerY.coerceIn(height / 2f, 100f - height / 2f),
            widthPercent = width,
            heightPercent = height
        )
    }

    fun toJson(): String {
        val controls = JSONArray()
        areas.values.sortedWith(compareBy<PanelHitArea>({ it.number }, { it.id })).forEach { area ->
            controls.put(
                JSONObject()
                    .put("id", area.id)
                    .put("number", area.number)
                    .put("label", area.label)
                    .put("action", area.action)
                    .put("anchor", JSONArray().put(area.anchorX).put(area.anchorY))
                    .put(
                        "boundsPercent",
                        JSONArray()
                            .put(area.centerXPercent.toDouble())
                            .put(area.centerYPercent.toDouble())
                            .put(area.widthPercent.toDouble())
                            .put(area.heightPercent.toDouble())
                    )
            )
        }
        return JSONObject()
            .put("naturalWidth", imageWidth)
            .put("naturalHeight", imageHeight)
            .put("coordinateUnit", "percent")
            .put("reference", "docs/reference/full-interface-and-buttons.png")
            .put("controls", controls)
            .toString(2)
    }

    companion object {
        fun load(context: Context): PanelMapState {
            val root = context.assets.open("ui/panel-map.json").bufferedReader(Charsets.UTF_8).use {
                JSONObject(it.readText())
            }
            val imageWidth = root.getInt("naturalWidth")
            val imageHeight = root.getInt("naturalHeight")
            require(imageWidth > 0 && imageHeight > 0) { "Panel map image dimensions must be positive" }
            require(root.getString("coordinateUnit") == "percent") { "Panel map coordinates must be percentages" }

            val controls = root.getJSONArray("controls")
            val areas = ArrayList<PanelHitArea>(controls.length())
            val ids = HashSet<String>()
            val anchors = HashSet<Pair<Int, Int>>()
            for (index in 0 until controls.length()) {
                val control = controls.getJSONObject(index)
                val anchor = control.getJSONArray("anchor")
                val bounds = control.getJSONArray("boundsPercent")
                require(anchor.length() == 2 && bounds.length() == 4) { "Invalid panel map entry at index $index" }
                val area = PanelHitArea(
                    id = control.getString("id"),
                    number = control.getInt("number"),
                    label = control.getString("label"),
                    action = control.getString("action"),
                    anchorX = anchor.getInt(0),
                    anchorY = anchor.getInt(1),
                    centerXPercent = bounds.getDouble(0).toFloat(),
                    centerYPercent = bounds.getDouble(1).toFloat(),
                    widthPercent = bounds.getDouble(2).toFloat(),
                    heightPercent = bounds.getDouble(3).toFloat()
                )
                require(ids.add(area.id)) { "Duplicate panel map id '${area.id}'" }
                require(anchors.add(area.anchorX to area.anchorY)) {
                    "Duplicate panel map anchor (${area.anchorX}, ${area.anchorY})"
                }
                require(
                    area.centerXPercent in 0f..100f &&
                        area.centerYPercent in 0f..100f &&
                        area.widthPercent in 0.5f..100f &&
                        area.heightPercent in 0.5f..100f
                ) { "Invalid bounds for panel map entry '${area.id}'" }
                areas.add(area)
            }
            return PanelMapState(imageWidth, imageHeight, areas)
        }
    }
}
