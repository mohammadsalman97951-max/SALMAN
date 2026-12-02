package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

private const val TAG = "VoiceAudioCapture"
private const val SAMPLE_RATE_HZ = 16000
private const val CHUNK_SAMPLES = 800 // 50ms per chunk at 16kHz
private const val PRE_ROLL_CHUNKS = 10 // ~500ms pre-speech buffer
private const val MIN_SPEECH_MS = 450L
private const val SILENCE_END_MS = 1150L
private const val MAX_UTTERANCE_MS = 11_000L
private const val MANUAL_IDLE_TIMEOUT_MS = 8_500L

class VoiceAudioCaptureService(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var captureJob: Job? = null
    private var sessionId = 0L

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _micAmplitude = MutableStateFlow(0f)
    val micAmplitude: StateFlow<Float> = _micAmplitude.asStateFlow()

    private val _statusHint = MutableStateFlow("")
    val statusHint: StateFlow<String> = _statusHint.asStateFlow()

    @Volatile
    private var manualFinalizeRequested = false

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun startCapture(
        continuousMode: Boolean,
        onAudioCaptured: (ByteArray) -> Unit,
        onNoSpeech: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (!hasMicPermission()) {
            _isListening.value = false
            _micAmplitude.value = 0f
            mainHandler.post { onError("Microphone permission is required.") }
            return
        }

        captureJob?.cancel()
        val currentSession = ++sessionId
        manualFinalizeRequested = false

        captureJob = scope.launch {
            var recorder: AudioRecord? = null
            try {
                recorder = createBestAudioRecord()
                if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                    if (currentSession == sessionId) {
                        _isListening.value = false
                        _micAmplitude.value = 0f
                        _statusHint.value = ""
                        mainHandler.post {
                            onError("Could not initialize microphone audio input.")
                        }
                    }
                    return@launch
                }

                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    if (currentSession == sessionId) {
                        _isListening.value = false
                        _micAmplitude.value = 0f
                        _statusHint.value = ""
                        mainHandler.post {
                            onError("Microphone is busy in another app.")
                        }
                    }
                    return@launch
                }

                _isListening.value = true
                _statusHint.value = "Listening (Direct Mic)..."

                val shortBuffer = ShortArray(CHUNK_SAMPLES)
                val preRoll = ArrayDeque<ByteArray>(PRE_ROLL_CHUNKS + 2)
                val speechPcm = ByteArrayOutputStream()

                var ambientRms = 420.0
                var speechStarted = false
                var speechStartTimeMs = 0L
                var lastVoiceTimeMs = 0L
                var listenStartTimeMs = System.currentTimeMillis()
                var consecutiveLoudChunks = 0
                var capturedResultBytes: ByteArray? = null

                while (isActive && currentSession == sessionId) {
                    val readCount = recorder.read(shortBuffer, 0, shortBuffer.size)
                    if (readCount < 0) {
                        Log.w(TAG, "AudioRecord.read returned error code: $readCount")
                        break
                    }
                    if (readCount == 0) continue

                    val rms = computeRms(shortBuffer, readCount)
                    val normalizedAmp = ((rms - 120.0) / 3200.0).toFloat().coerceIn(0f, 1f)
                    _micAmplitude.value = normalizedAmp

                    val chunkBytes = shortsToLittleEndianBytes(shortBuffer, readCount)
                    val now = System.currentTimeMillis()
                    val dynamicThreshold = maxOf(620.0, ambientRms * 2.35).coerceAtMost(3000.0)

                    if (!speechStarted) {
                        if (preRoll.size >= PRE_ROLL_CHUNKS) {
                            preRoll.removeFirst()
                        }
                        preRoll.addLast(chunkBytes)

                        val isStrongBurst = rms > dynamicThreshold * 1.75
                        if (rms > dynamicThreshold) {
                            consecutiveLoudChunks++
                        } else {
                            consecutiveLoudChunks = 0
                            // Slowly adapt noise floor while quiet
                            ambientRms = (ambientRms * 0.90 + rms * 0.10).coerceIn(180.0, 1400.0)
                        }

                        if (isStrongBurst || consecutiveLoudChunks >= 2) {
                            speechStarted = true
                            speechStartTimeMs = now
                            lastVoiceTimeMs = now
                            _statusHint.value = "Hearing your voice..."
                            for (preChunk in preRoll) {
                                speechPcm.write(preChunk)
                            }
                            preRoll.clear()
                        } else if (manualFinalizeRequested) {
                            break
                        } else if (!continuousMode && (now - listenStartTimeMs) >= MANUAL_IDLE_TIMEOUT_MS) {
                            break
                        } else if (continuousMode && (now - listenStartTimeMs) >= 18_000L) {
                            // Periodic check in continuous mode so buffer/floor stays fresh
                            listenStartTimeMs = now
                            preRoll.clear()
                        }
                    } else {
                        speechPcm.write(chunkBytes)
                        if (rms > dynamicThreshold * 0.80) {
                            lastVoiceTimeMs = now
                        }
                        val speechElapsed = now - speechStartTimeMs
                        val silenceElapsed = now - lastVoiceTimeMs

                        val enoughAudio = speechElapsed >= MIN_SPEECH_MS
                        val silenceComplete = enoughAudio && silenceElapsed >= SILENCE_END_MS
                        val maxLengthReached = speechElapsed >= MAX_UTTERANCE_MS
                        val manualDone = manualFinalizeRequested && speechPcm.size() >= (SAMPLE_RATE_HZ)

                        if (silenceComplete || maxLengthReached || manualDone) {
                            capturedResultBytes = encodePcm16MonoToWav(speechPcm.toByteArray())
                            break
                        }
                    }
                }

                // If user tapped stop cleanly right after speaking >= 0.45s, still process it
                if (capturedResultBytes == null && manualFinalizeRequested && speechStarted &&
                    speechPcm.size() >= (SAMPLE_RATE_HZ * 2 * 45 / 100)
                ) {
                    capturedResultBytes = encodePcm16MonoToWav(speechPcm.toByteArray())
                }

                if (currentSession == sessionId) {
                    _isListening.value = false
                    _micAmplitude.value = 0f
                    _statusHint.value = ""

                    val wav = capturedResultBytes
                    if (wav != null && wav.size > 44) {
                        mainHandler.post { onAudioCaptured(wav) }
                    } else if (!manualFinalizeRequested) {
                        mainHandler.post { onNoSpeech() }
                    }
                }
            } catch (_: CancellationException) {
                if (currentSession == sessionId) {
                    _isListening.value = false
                    _micAmplitude.value = 0f
                    _statusHint.value = ""
                }
            } catch (e: Exception) {
                Log.e(TAG, "Audio capture error", e)
                if (currentSession == sessionId) {
                    _isListening.value = false
                    _micAmplitude.value = 0f
                    _statusHint.value = ""
                    mainHandler.post {
                        onError("Microphone recording error — please check audio settings or type your message.")
                    }
                }
            } finally {
                runCatching {
                    if (recorder?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                }
                runCatching { recorder?.release() }
            }
        }
    }

    fun stopListening(commitIfSpeechDetected: Boolean = false) {
        if (commitIfSpeechDetected) {
            manualFinalizeRequested = true
            return
        }
        sessionId++
        manualFinalizeRequested = false
        captureJob?.cancel()
        captureJob = null
        _isListening.value = false
        _micAmplitude.value = 0f
        _statusHint.value = ""
    }

    fun shutdown() {
        stopListening(commitIfSpeechDetected = false)
        scope.cancel()
    }

    private fun createBestAudioRecord(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 4)

        val bufSize = (minBuf * 2).coerceAtLeast(CHUNK_SAMPLES * 8)
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.DEFAULT
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }

    private fun computeRms(samples: ShortArray, count: Int): Double {
        if (count <= 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / count)
    }

    private fun shortsToLittleEndianBytes(samples: ShortArray, count: Int): ByteArray {
        val byteBuf = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            byteBuf.putShort(samples[i])
        }
        return byteBuf.array()
    }

    private fun encodePcm16MonoToWav(pcmData: ByteArray): ByteArray {
        val totalDataLen = pcmData.size + 36
        val byteRate = SAMPLE_RATE_HZ * 1 * 16 / 8
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalDataLen)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // AudioFormat = 1 (PCM)
        header.putShort(1) // Channels = 1 (Mono)
        header.putInt(SAMPLE_RATE_HZ)
        header.putInt(byteRate)
        header.putShort(2) // BlockAlign = 1 * 16 / 8
        header.putShort(16) // BitsPerSample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcmData.size)

        val out = ByteArray(44 + pcmData.size)
        System.arraycopy(header.array(), 0, out, 0, 44)
        System.arraycopy(pcmData, 0, out, 44, pcmData.size)
        return out
    }
}
