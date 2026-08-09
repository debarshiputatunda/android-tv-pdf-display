package com.debarshiputatunda.tvpdfdisplay.ui.player

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerKeyHandlerTest {
    @Test
    fun remote_and_media_keys_map_to_player_actions() {
        assertEquals(
            PlayerAction.Previous,
            PlayerKeyHandler.action(KeyEvent.KEYCODE_DPAD_LEFT, overlayVisible = false),
        )
        assertEquals(
            PlayerAction.Next,
            PlayerKeyHandler.action(KeyEvent.KEYCODE_DPAD_RIGHT, overlayVisible = false),
        )
        assertEquals(
            PlayerAction.TogglePause,
            PlayerKeyHandler.action(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, false),
        )
        assertEquals(
            PlayerAction.ShowOverlay,
            PlayerKeyHandler.action(KeyEvent.KEYCODE_DPAD_CENTER, false),
        )
        assertEquals(
            PlayerAction.OpenExitDialog,
            PlayerKeyHandler.action(KeyEvent.KEYCODE_BACK, false),
        )
    }
}
