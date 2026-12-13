package com.simplemap.china.navigation

import com.simplemap.china.data.ChinaBounds
import com.simplemap.china.data.GeoCoordinate
import com.simplemap.china.data.NavigationProgress
import com.simplemap.china.data.RouteResult

/**
 * Pure Kotlin turn-by-turn navigation tracker.
 * Evaluates user coordinates against route steps, tracks remaining distance/time,
 * detects arrival, and flags off-route deviations for automatic rerouting.
 */
class NavigationEngine(
    private val route: RouteResult,
    private val arrivalThresholdMeters: Double = 28.0,
    private val stepAdvanceThresholdMeters: Double = 25.0,
    private val offRouteThresholdMeters: Double = 65.0
) {
    private var currentStepIndex: Int = 0
    private var lastAnnouncedStep: Int = -1
    private var preTurnAnnouncedStep: Int = -1

    data class UpdateResult(
        val progress: NavigationProgress,
        val voicePrompt: String?
    )

    fun start(): UpdateResult {
        currentStepIndex = 0
        lastAnnouncedStep = 0
        preTurnAnnouncedStep = -1
        val steps = route.steps
        val firstStep = steps.first()
        val nextStep = steps.getOrNull(1)
        val initialPrompt = "开始导航，全程${ChinaBounds.formatDistance(route.distanceMeters)}，" +
            "预计${ChinaBounds.formatDuration(route.durationSeconds)}。${firstStep.instruction}"

        return UpdateResult(
            progress = NavigationProgress(
                currentStepIndex = 0,
                currentStep = firstStep,
                nextStep = nextStep,
                distanceToManeuverMeters = firstStep.distanceMeters,
                remainingDistanceMeters = route.distanceMeters,
                remainingDurationSeconds = route.durationSeconds,
                arrived = false,
                offRoute = false
            ),
            voicePrompt = initialPrompt
        )
    }

    fun updateLocation(userLocation: GeoCoordinate): UpdateResult {
        val steps = route.steps
        if (steps.isEmpty()) {
            error("Route contains no steps")
        }

        val destination = route.destination.coordinate
        val distToDestination = ChinaBounds.distanceMeters(userLocation, destination)
        if (distToDestination <= arrivalThresholdMeters) {
            val lastStep = steps.last()
            val voice = if (lastAnnouncedStep != steps.lastIndex) {
                lastAnnouncedStep = steps.lastIndex
                "您已到达目的地${route.destination.name}附近，导航结束"
            } else null

            return UpdateResult(
                progress = NavigationProgress(
                    currentStepIndex = steps.lastIndex,
                    currentStep = lastStep,
                    nextStep = null,
                    distanceToManeuverMeters = 0.0,
                    remainingDistanceMeters = 0.0,
                    remainingDurationSeconds = 0.0,
                    arrived = true,
                    offRoute = false
                ),
                voicePrompt = voice
            )
        }

        // Advance step when close to the next step's maneuver point
        while (currentStepIndex + 1 < steps.size) {
            val nextManeuver = steps[currentStepIndex + 1].maneuverLocation
            val distToNext = ChinaBounds.distanceMeters(userLocation, nextManeuver)
            if (distToNext <= stepAdvanceThresholdMeters) {
                currentStepIndex++
            } else {
                break
            }
        }

        val currentStep = steps[currentStepIndex]
        val nextStep = steps.getOrNull(currentStepIndex + 1)

        val distToManeuver = if (nextStep != null) {
            ChinaBounds.distanceMeters(userLocation, nextStep.maneuverLocation)
        } else {
            distToDestination
        }

        val tailDistance = steps.drop(currentStepIndex + 1).sumOf { it.distanceMeters }
        val tailDuration = steps.drop(currentStepIndex + 1).sumOf { it.durationSeconds }
        val stepRatio = if (currentStep.distanceMeters > 1.0) {
            (distToManeuver / currentStep.distanceMeters).coerceIn(0.0, 1.0)
        } else 0.0

        val remainingDist = distToManeuver + tailDistance
        val remainingDur = currentStep.durationSeconds * stepRatio + tailDuration

        val deviation = ChinaBounds.distanceToPolylineMeters(userLocation, route.polyline)
        val isOffRoute = deviation > offRouteThresholdMeters

        var voicePrompt: String? = null
        if (currentStepIndex != lastAnnouncedStep) {
            lastAnnouncedStep = currentStepIndex
            voicePrompt = currentStep.instruction
        } else if (nextStep != null && distToManeuver in 40.0..140.0 && preTurnAnnouncedStep != currentStepIndex + 1) {
            preTurnAnnouncedStep = currentStepIndex + 1
            voicePrompt = "前方${ChinaBounds.formatShortStepDistance(distToManeuver)}，${nextStep.instruction}"
        }

        return UpdateResult(
            progress = NavigationProgress(
                currentStepIndex = currentStepIndex,
                currentStep = currentStep,
                nextStep = nextStep,
                distanceToManeuverMeters = distToManeuver,
                remainingDistanceMeters = remainingDist,
                remainingDurationSeconds = remainingDur,
                arrived = false,
                offRoute = isOffRoute
            ),
            voicePrompt = voicePrompt
        )
    }
}
