package com.crux.auto.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.crux.core.FaithBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class FaithUiState(
    val mode: String = "off",
    val modeName: String = "Off",
    val snapshot: FaithBridge.FaithSnapshot? = null,
    val stations: List<FaithBridge.StationInfo> = emptyList(),
    val radioTitle: String = "Devotional Radio",
    val routePrayerWarning: String? = null
)

class FaithRepository(private val appContext: Context) {

    private val _state = MutableStateFlow(FaithUiState())
    val state: StateFlow<FaithUiState> = _state.asStateFlow()

    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var focusRequest: AudioFocusRequest? = null

    init {
        refresh(Double.NaN, Double.NaN, 0.0)
    }

    fun setMode(modeKey: String, lat: Double, lon: Double, activeEtaSec: Double = 0.0) {
        FaithBridge.setMode(appContext, modeKey)
        refresh(lat, lon, activeEtaSec)
    }

    fun refresh(lat: Double, lon: Double, activeEtaSec: Double = 0.0) {
        val mode = FaithBridge.getMode(appContext)
        val snap = FaithBridge.getSnapshot(appContext, lat, lon)
        val stations = FaithBridge.getStations(mode)
        val title = FaithBridge.getRadioTitle(mode)

        val secToPrayer = FaithBridge.secondsUntilNextPrayer(appContext, lat, lon)
        val warning = computeRoutePrayerWarning(
            activeEtaSec = activeEtaSec,
            secondsUntilNextPrayer = secToPrayer,
            nextPrayerTitle = snap.nextTitle
        )

        _state.value = FaithUiState(
            mode = mode,
            modeName = snap.modeDisplayName,
            snapshot = snap,
            stations = stations,
            radioTitle = title,
            routePrayerWarning = warning
        )
    }

    fun speakTravelPrayer() {
        val snap = _state.value.snapshot ?: return
        val spoken = buildString {
            if (snap.prayerTitle.isNotBlank()) append(snap.prayerTitle).append(". ")
            if (snap.prayerTranslation.isNotBlank()) append(snap.prayerTranslation)
            else if (snap.prayerTranslit.isNotBlank()) append(snap.prayerTranslit)
        }.trim()
        if (spoken.isBlank()) return

        if (tts == null) {
            tts = TextToSpeech(appContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.language = Locale.getDefault()
                    speakInternal(spoken)
                }
            }
        } else if (ttsReady) {
            speakInternal(spoken)
        }
    }

    private fun speakInternal(text: String) {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .build()
        focusRequest = req
        audioManager.requestAudioFocus(req)

        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { abandonFocus() }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { abandonFocus() }
        })
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "crux_travel_prayer")
    }

    private fun abandonFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    fun shutdown() {
        abandonFocus()
        tts?.shutdown()
        tts = null
    }

    companion object {
        fun computeRoutePrayerWarning(
            activeEtaSec: Double,
            secondsUntilNextPrayer: Int,
            nextPrayerTitle: String
        ): String? {
            if (activeEtaSec <= 0.0 || secondsUntilNextPrayer <= 0) return null
            if (activeEtaSec > secondsUntilNextPrayer && secondsUntilNextPrayer <= 5400) {
                val mins = maxOf(1, secondsUntilNextPrayer / 60)
                return "$nextPrayerTitle in $mins min (before ETA) — tap Worship for a stop on route"
            }
            return null
        }
    }
}
