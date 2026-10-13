package com.nown.app.domain.usecase

class ShouldBlockApp(
    private val isSessionActive: () -> Boolean,
    private val selectedPackages: () -> Set<String>,
    private val isPackageBlockable: (String) -> Boolean = { true },
) {
    operator fun invoke(packageName: String): Boolean =
        isSessionActive() && packageName in selectedPackages() && isPackageBlockable(packageName)
}
