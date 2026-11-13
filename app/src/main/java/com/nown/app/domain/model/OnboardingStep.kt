package com.nown.app.domain.model

/** Onboarding steps in the order they are shown. */
enum class OnboardingStep {
    INTRO,
    PUCK,

    // Before the permissions: without Background autostart HyperOS stops Nown's
    // accessibility service when the app is swiped away and does not restart
    // it, although Android keeps listing the service as on.
    HYPEROS,
    GUARD,
    ACTIVITY,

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
 * [step] if this sequence contains it, otherwise the closest later step that it
 * does contain (e.g. Presence Guard for HyperOS on a non-Xiaomi device), or the
 * last step when nothing follows.
 */
fun List<OnboardingStep>.coerce(step: OnboardingStep): OnboardingStep =
    firstOrNull { it.ordinal >= step.ordinal } ?: last()

/** The step before [step], or null at the start. */
fun List<OnboardingStep>.previous(step: OnboardingStep): OnboardingStep? =
    getOrNull(indexOf(step) - 1)

/** The step after [step], or null when [step] is the last one. */
fun List<OnboardingStep>.next(step: OnboardingStep): OnboardingStep? =
    getOrNull(indexOf(step) + 1)

/**
 * The next step after [step] that still needs the user, or null when every
 * later step is already done. Used when setup is entered from a start request,
 * so a single missing requirement does not drag the user through finished steps.
 */
fun List<OnboardingStep>.nextPending(step: OnboardingStep, isDone: (OnboardingStep) -> Boolean): OnboardingStep? =
    drop(indexOf(step) + 1).firstOrNull { !isDone(it) }
