package com.nown.app.domain.model

/** Onboarding steps in the order they are shown. */
enum class OnboardingStep {
    INTRO,
    PUCK,
    GUARD,
    ACTIVITY,
    HYPEROS,
    ;

    companion object {
        /** The steps a device goes through; HyperOS only where it is required. */
        fun sequence(requiresHyperOsSetup: Boolean): List<OnboardingStep> =
            if (requiresHyperOsSetup) entries else entries - HYPEROS
    }
}

/** [step] if this sequence contains it, otherwise the last step (e.g. HyperOS off Xiaomi). */
fun List<OnboardingStep>.coerce(step: OnboardingStep): OnboardingStep =
    if (step in this) step else last()

/** The step before [step], or null at the start. */
fun List<OnboardingStep>.previous(step: OnboardingStep): OnboardingStep? =
    getOrNull(indexOf(step) - 1)
