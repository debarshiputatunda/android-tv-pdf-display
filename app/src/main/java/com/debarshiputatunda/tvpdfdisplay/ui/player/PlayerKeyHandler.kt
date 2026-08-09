package com.debarshiputatunda.tvpdfdisplay.ui.player

import android.view.KeyEvent

sealed interface PlayerAction {
    data object Previous : PlayerAction

    data object Next : PlayerAction

    data object TogglePause : PlayerAction

    data object ShowOverlay : PlayerAction

    data object OpenExitDialog : PlayerAction

    data object Continue : PlayerAction

    data object PauseHome : PlayerAction

    data object StopReset : PlayerAction
}

object PlayerKeyHandler {
    fun action(keyCode: Int, overlayVisible: Boolean): PlayerAction? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_LEFT -> if (overlayVisible) null else PlayerAction.Previous
        KeyEvent.KEYCODE_MEDIA_PREVIOUS -> PlayerAction.Previous

        KeyEvent.KEYCODE_DPAD_RIGHT -> if (overlayVisible) null else PlayerAction.Next
        KeyEvent.KEYCODE_MEDIA_NEXT -> PlayerAction.Next

        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE,
        -> PlayerAction.TogglePause

        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_ENTER,
        -> if (overlayVisible) null else PlayerAction.ShowOverlay

        KeyEvent.KEYCODE_BACK -> PlayerAction.OpenExitDialog
        else -> null
    }
}
