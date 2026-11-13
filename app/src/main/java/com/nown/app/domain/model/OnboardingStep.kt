package com.nown.app.domain.model

/** Onboarding steps in the order they are shown. */
enum class OnboardingStep {
    INTRO,
    PUCK,
    GUARD,
    ACTIVITY,
    HYPEROS,

    /** Optional: asks for the notification permission; never blocks a session. */
    NOTIFICATIONS,
    ;

    companion object {
        /**
         * The steps a device goes through: HyperOS only where it is required,
         * the optional notifications step only when Nown should ask for it.
         */
        fun sequence(requiresHyperOsSetup: Boolean, asksForNotifications: Boolean = false): List<OnboardingStep> =
            entries.filter { step ->
                when (step) {
                    HYPEROS -> requiresHyperOsSetup
                    NOTIFICATIONS -> asksForNotifications
                    else -> true
                }
            }
    }
}

/**
 * [step] if this sequence contains it, otherwise the closest earlier step that
 * it does contain (e.g. App activity for HyperOS on a non-Xiaomi device).
 */
fun List<OnboardingStep>.coerce(step: OnboardingStep): OnboardingStep =
    lastOrNull { it.ordinal <= step.ordinal } ?: first()

/** The step before [step], or null at the start. */
fun List<OnboardingStep>.previous(step: OnboardingStep): OnboardingStep? =
    getOrNull(indexOf(step) - 1)

/** The step after [step], or null when [step] is the last one. */
fun List<OnboardingStep>.next(step: OnboardingStep): OnboardingStep? =
    getOrNull(indexOf(step) + 1)
