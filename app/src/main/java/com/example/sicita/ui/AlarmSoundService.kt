package com.example.sicita.ui

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.sicita.R

class AlarmSoundService : Service(), MediaPlayer.OnPreparedListener, MediaPlayer.OnErrorListener, AudioManager.OnAudioFocusChangeListener {

    companion object {
        const val ACTION_PLAY = "com.example.sicita.ACTION_PLAY"
        const val ACTION_STOP = "com.example.sicita.ACTION_STOP"
        private const val TAG = "AlarmSoundService_DEBUG"
    }

    private var mediaPlayer: MediaPlayer? = null
    private var audioManager: AudioManager? = null

    override fun onAudioFocusChange(focusChange: Int) {
        Log.d(TAG, "onAudioFocusChange: Status berubah ke -> $focusChange")
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
            Log.w(TAG, "Audio focus HILANG. Menghentikan service.")
            handleActionStop()
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        Log.d(TAG, ">>> Service DIBUAT (onCreate)")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            Log.w(TAG, "Service di-restart oleh sistem (intent null). Menghentikan.")
            handleActionStop()
            return START_NOT_STICKY
        }

        Log.d(TAG, ">>> Perintah DITERIMA (onStartCommand) dengan aksi: ${intent.action}")
        when (intent.action) {
            ACTION_PLAY -> handleActionPlay()
            ACTION_STOP -> handleActionStop()
        }

        return START_STICKY
    }

    private fun handleActionPlay() {
        Log.d(TAG, "--- Memulai Aksi PLAY (handleActionPlay) ---")

        // ▼▼▼ PERBAIKAN DIMULAI DI SINI ▼▼▼
        // Ambil preferensi volume dari awal
        val settingsPref = getSharedPreferences("settings_prefs", Context.MODE_PRIVATE)
        val volumePercentage = settingsPref.getInt("alarm_volume", 100)

        // Jika volume disetel ke 0 (mute), JANGAN PERNAH memulai pemutar media.
        // Hentikan service dan langsung keluar dari fungsi ini.
        if (volumePercentage == 0) {
            Log.w(TAG, "Volume diatur ke 0% (Mute). Pemutaran suara dilewati. Service dihentikan.")
            handleActionStop() // Panggil fungsi cleanup dan stop
            return
        }
        // ▲▲▲ AKHIR PERBAIKAN ▲▲▲

        releaseMediaPlayer()

        if (!requestAudioFocus()) {
            Log.e(TAG, "GAGAL mendapatkan audio focus. Pemutaran dibatalkan.")
            stopSelf()
            return
        }
        Log.d(TAG, "BERHASIL mendapatkan audio focus.")

        audioManager?.let { am ->
            val maxVolume = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            // Hitung target volume berdasarkan persentase. Pastikan tidak kurang dari 0.
            val targetVolume = (volumePercentage / 100.0f * maxVolume).toInt().coerceAtLeast(0)

            Log.d(TAG, "Volume preference: $volumePercentage%. Max stream volume: $maxVolume. Target volume: $targetVolume")

            am.setStreamVolume(AudioManager.STREAM_ALARM, targetVolume, 0)

            val newVolume = am.getStreamVolume(AudioManager.STREAM_ALARM)
            Log.d(TAG, "Volume alarm aktual DIATUR ke: $newVolume")
        }

        try {
            createServiceNotificationChannel()
            val notification = createNotification("Layanan alarm peringatan aktif...")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(2, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(2, notification)
            }
            Log.d(TAG, "Service dimulai di foreground.")

            Log.d(TAG, "Mempersiapkan MediaPlayer...")
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                val uri = Uri.parse("android.resource://$packageName/${R.raw.sirene_peringatan}")
                Log.d(TAG, "Sumber suara: $uri")
                setDataSource(applicationContext, uri)
                isLooping = true
                setOnPreparedListener(this@AlarmSoundService)
                setOnErrorListener(this@AlarmSoundService)
                prepareAsync()
            }
            Log.d(TAG, "MediaPlayer.prepareAsync() dipanggil.")
        } catch (e: Exception) {
            Log.e(TAG, "ERROR di dalam blok try handleActionPlay", e)
            handleActionStop()
        }
    }

    private fun handleActionStop() {
        Log.d(TAG, "--- Memulai Aksi STOP (handleActionStop) ---")
        releaseMediaPlayer()
        abandonAudioFocus()
        stopForeground(true)
        stopSelf()
        Log.d(TAG, "Service dihentikan via handleActionStop().")
    }

    private fun releaseMediaPlayer() {
        mediaPlayer?.let {
            if (it.isPlaying) {
                Log.d(TAG, "MediaPlayer sedang berbunyi, menghentikan...")
                it.stop()
            }
            it.release()
            Log.d(TAG, "Instance MediaPlayer dilepaskan.")
        }
        mediaPlayer = null
    }

    override fun onPrepared(mp: MediaPlayer?) {
        Log.d(TAG, "MediaPlayer SIAP (onPrepared). Memulai pemutaran suara...")
        mp?.start()
        Log.d(TAG, "MediaPlayer.start() dipanggil.")
    }

    override fun onError(mp: MediaPlayer?, what: Int, extra: Int): Boolean {
        Log.e(TAG, "!!! MediaPlayer ERROR !!! Kode What: $what, Kode Extra: $extra")
        handleActionStop()
        return true
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.w(TAG, ">>> Service DIHANCURKAN (onDestroy) <<<")
        releaseMediaPlayer()
        abandonAudioFocus()
    }

    private fun requestAudioFocus(): Boolean {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager?.requestAudioFocus(
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(this)
                    .build()
            )
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(this, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager?.abandonAudioFocusRequest(
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setOnAudioFocusChangeListener(this)
                    .build()
            )
        } else {
            @Suppress("DEPRECATION")
            audioManager?.abandonAudioFocus(this)
        }
    }

    private fun createNotification(contentText: String): Notification {
        return NotificationCompat.Builder(this, "AlarmServiceChannel")
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("SiCita Alarm")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createServiceNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("AlarmServiceChannel", "Layanan Alarm", NotificationManager.IMPORTANCE_LOW)
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}