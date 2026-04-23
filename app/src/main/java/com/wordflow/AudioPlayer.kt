package com.wordflow

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.net.URLEncoder

/**
 * 简单的单词发音播放器（有道词典接口）
 */
object AudioPlayer {
    private var mediaPlayer: MediaPlayer? = null

    fun speak(word: String) {
        mediaPlayer?.release()
        mediaPlayer = null

        val encoded = URLEncoder.encode(word, "UTF-8")
        val url = "https://dict.youdao.com/dictvoice?audio=$encoded&type=2"

        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { it.start() }
            setOnCompletionListener {
                it.release()
                if (mediaPlayer == it) mediaPlayer = null
            }
            setOnErrorListener { mp, _, _ ->
                mp.release()
                if (mediaPlayer == mp) mediaPlayer = null
                true
            }
            setDataSource(url)
            prepareAsync()
        }
    }

    fun release() {
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
