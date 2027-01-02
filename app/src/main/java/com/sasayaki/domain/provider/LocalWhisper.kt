package com.sasayaki.domain.provider

/** whisperctl selects the weights. This model name is the one sent to its API. */
object LocalWhisper {
    const val PORT = 18765
    const val URL = "http://127.0.0.1:$PORT"
    const val MODEL = "whisper-1"
    const val LANGUAGE = "ru"
    const val NAME = "Whisper (Termux)"
}
