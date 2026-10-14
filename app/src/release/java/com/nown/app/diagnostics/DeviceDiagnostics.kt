package com.nown.app.diagnostics

/** Release builds never collect or emit device diagnostics. */
@Suppress("UNUSED_PARAMETER")
object DeviceDiagnostics {
    fun signal(source: String, packageName: String?) = Unit

    fun event(name: String, detail: String) = Unit
}
