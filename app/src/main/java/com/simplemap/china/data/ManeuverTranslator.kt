package com.simplemap.china.data

/**
 * Converts OSRM maneuver types and modifiers into concise, natural Chinese turn-by-turn instructions.
 */
object ManeuverTranslator {

    data class TranslatedManeuver(
        val text: String,
        val iconType: ManeuverIconType
    )

    fun translate(
        type: String,
        modifier: String?,
        roadName: String,
        exitNumber: Int? = null
    ): TranslatedManeuver {
        val cleanRoad = roadName.trim()
        val intoRoad = if (cleanRoad.isNotEmpty()) "进入$cleanRoad" else ""
        val alongRoad = if (cleanRoad.isNotEmpty()) "沿$cleanRoad" else ""

        return when (type) {
            "depart" -> TranslatedManeuver(
                text = if (alongRoad.isNotEmpty()) "从当前位置出发，${alongRoad}前行" else "从当前位置出发",
                iconType = ManeuverIconType.DEPART
            )

            "arrive" -> {
                val side = when (modifier) {
                    "left" -> "，目的地在左侧"
                    "right" -> "，目的地在右侧"
                    else -> ""
                }
                TranslatedManeuver(
                    text = "到达目的地$side",
                    iconType = ManeuverIconType.ARRIVE
                )
            }

            "roundabout", "rotary" -> {
                val exitText = if (exitNumber != null && exitNumber > 0) {
                    "进入环岛，从第${exitNumber}出口驶出"
                } else {
                    "进入环岛并驶出"
                }
                val suffix = if (intoRoad.isNotEmpty()) "，$intoRoad" else ""
                TranslatedManeuver(
                    text = "$exitText$suffix",
                    iconType = ManeuverIconType.ROUNDABOUT
                )
            }

            "exit roundabout", "exit rotary" -> TranslatedManeuver(
                text = if (intoRoad.isNotEmpty()) "驶出环岛$intoRoad" else "驶出环岛",
                iconType = ManeuverIconType.ROUNDABOUT
            )

            "off ramp" -> {
                val dir = modifierToVerb(modifier, defaultVerb = "驶出匝道")
                TranslatedManeuver(
                    text = if (intoRoad.isNotEmpty()) "${dir}下匝道$intoRoad" else "${dir}下匝道",
                    iconType = modifierToIcon(modifier)
                )
            }

            "on ramp" -> {
                val dir = modifierToVerb(modifier, defaultVerb = "驶入匝道")
                TranslatedManeuver(
                    text = if (intoRoad.isNotEmpty()) "${dir}上匝道$intoRoad" else "${dir}上匝道",
                    iconType = modifierToIcon(modifier)
                )
            }

            "fork" -> {
                val dir = when (modifier) {
                    "left", "slight left" -> "靠左行驶"
                    "right", "slight right" -> "靠右行驶"
                    else -> "保持直行"
                }
                TranslatedManeuver(
                    text = if (intoRoad.isNotEmpty()) "前方岔路$dir，$intoRoad" else "前方岔路$dir",
                    iconType = modifierToIcon(modifier)
                )
            }

            "merge" -> {
                val dir = when (modifier) {
                    "left", "slight left" -> "向左并道"
                    "right", "slight right" -> "向右并道"
                    else -> "并入主路"
                }
                TranslatedManeuver(
                    text = if (intoRoad.isNotEmpty()) "$dir$intoRoad" else dir,
                    iconType = modifierToIcon(modifier)
                )
            }

            "end of road" -> {
                val dir = modifierToVerb(modifier, defaultVerb = "转弯")
                TranslatedManeuver(
                    text = if (intoRoad.isNotEmpty()) "前方丁字路口$dir$intoRoad" else "前方丁字路口$dir",
                    iconType = modifierToIcon(modifier)
                )
            }

            "continue", "new name" -> {
                if (modifier == "uturn") {
                    TranslatedManeuver("前方掉头$intoRoad", ManeuverIconType.UTURN)
                } else {
                    val text = if (alongRoad.isNotEmpty()) "继续${alongRoad}直行" else "继续直行"
                    TranslatedManeuver(text, ManeuverIconType.STRAIGHT)
                }
            }

            "turn" -> {
                val verb = modifierToVerb(modifier, defaultVerb = "直行")
                val text = when {
                    verb == "直行" && alongRoad.isNotEmpty() -> "继续${alongRoad}直行"
                    intoRoad.isNotEmpty() -> "$verb$intoRoad"
                    else -> verb
                }
                TranslatedManeuver(text, modifierToIcon(modifier))
            }

            else -> {
                val verb = modifierToVerb(modifier, defaultVerb = "继续前行")
                TranslatedManeuver(
                    text = if (intoRoad.isNotEmpty()) "$verb$intoRoad" else verb,
                    iconType = modifierToIcon(modifier)
                )
            }
        }
    }

    private fun modifierToVerb(modifier: String?, defaultVerb: String): String = when (modifier) {
        "uturn" -> "掉头"
        "sharp right" -> "向右急转"
        "right" -> "右转"
        "slight right" -> "向右前方行驶"
        "straight" -> "直行"
        "slight left" -> "向左前方行驶"
        "left" -> "左转"
        "sharp left" -> "向左急转"
        else -> defaultVerb
    }

    private fun modifierToIcon(modifier: String?): ManeuverIconType = when (modifier) {
        "uturn" -> ManeuverIconType.UTURN
        "sharp right" -> ManeuverIconType.SHARP_RIGHT
        "right" -> ManeuverIconType.RIGHT
        "slight right" -> ManeuverIconType.SLIGHT_RIGHT
        "straight" -> ManeuverIconType.STRAIGHT
        "slight left" -> ManeuverIconType.SLIGHT_LEFT
        "left" -> ManeuverIconType.LEFT
        "sharp left" -> ManeuverIconType.SHARP_LEFT
        else -> ManeuverIconType.STRAIGHT
    }
}
