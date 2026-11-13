package com.nown.app.core.util

object NownActions {
    const val ACTION_SESSION_CHANGED = "com.nown.app.action.SESSION_CHANGED"
    const val ACTION_FOREGROUND_PACKAGE = "com.nown.app.action.FOREGROUND_PACKAGE"

    /**
     * Sent by MainActivity when Nown's own UI starts or stops filling the screen.
     * The block overlay must never cover Nown itself, e.g. the end-session dialog
     * opened by a puck tap on a blocked app.
     */
    const val ACTION_NOWN_UI_VISIBILITY = "com.nown.app.action.NOWN_UI_VISIBILITY"
    const val EXTRA_VISIBLE = "visible"
    const val EXTRA_PACKAGE_NAME = "package_name"
    const val EXTRA_UI_ACTION = "ui_action"
}
