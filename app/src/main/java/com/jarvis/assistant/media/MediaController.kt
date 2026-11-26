package com.jarvis.assistant.media

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.view.KeyEvent

class MediaController(
    private val context: Context
) {

    fun play(): String {
        return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY)
    }

    fun pause(): String {
        return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE)
    }

    fun togglePlayback(): String {
        return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
    }

    fun next(): String {
        return sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previous(): String {
        return sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    fun setVolumeUp(): String {
        return adjustVolume(AudioManager.ADJUST_RAISE)
    }

    fun setVolumeDown(): String {
        return adjustVolume(AudioManager.ADJUST_LOWER)
    }

    fun mute(): String {
        return adjustVolume(AudioManager.ADJUST_MUTE)
    }

    private fun sendMediaKey(keyCode: Int): String {
        return try {
            val audioManager = context.getSystemService(
                Context.AUDIO_SERVICE
            ) as AudioManager

            val downEvent = KeyEvent(
                KeyEvent.ACTION_DOWN,
                keyCode
            )

            val upEvent = KeyEvent(
                KeyEvent.ACTION_UP,
                keyCode
            )

            audioManager.dispatchMediaKeyEvent(downEvent)
            audioManager.dispatchMediaKeyEvent(upEvent)

            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> "Odesílám příkaz přehrát."
                KeyEvent.KEYCODE_MEDIA_PAUSE -> "Odesílám příkaz pozastavit."
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "Přepínám přehrávání."
                KeyEvent.KEYCODE_MEDIA_NEXT -> "Přeskakuji na další skladbu."
                KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "Vracím se na předchozí skladbu."
                else -> "Odesílám mediální příkaz."
            }
        } catch (_: Exception) {
            "Mediální příkaz se nepodařilo odeslat."
        }
    }

    private fun adjustVolume(direction: Int): String {
        return try {
            val audioManager = context.getSystemService(
                Context.AUDIO_SERVICE
            ) as AudioManager

            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )

            when (direction) {
                AudioManager.ADJUST_RAISE -> "Zvyšuji hlasitost hudby."
                AudioManager.ADJUST_LOWER -> "Snižuji hlasitost hudby."
                AudioManager.ADJUST_MUTE -> "Ztišuji hudbu."
                else -> "Měním hlasitost hudby."
            }
        } catch (_: Exception) {
            "Hlasitost médií se nepodařilo změnit."
        }
    }
}
