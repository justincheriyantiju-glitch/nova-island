package com.nova.island

import android.app.*
import android.os.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.*
import android.widget.*
import android.net.Uri
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.content.pm.ServiceInfo
import android.content.Context
import java.util.concurrent.TimeUnit

private const val CHANNEL = "nova_island"
private const val NOTIFICATION_ID = 701

class MainActivity : Activity() {

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 28, 28, 28)
            setBackgroundColor(Color.rgb(8, 8, 8))
        }

        val title = TextView(this).apply {
            text = "NOVA ISLAND"
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val description = TextView(this).apply {
            text = "A little island. A bigger experience."
            textSize = 14f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
        }

        fun button(text: String, action: () -> Unit) =
            Button(this).apply {
                this.text = text
                setOnClickListener { action() }
            }

        root.addView(title)
        root.addView(description)

        root.addView(button("ENABLE DISPLAY OVERLAY") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        })

        root.addView(button("ENABLE NOTIFICATION ACCESS") {
            startActivity(
                Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
            )
        })

        root.addView(button("ACTIVATE NOVA ISLAND") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(
                    this,
                    "Enable overlay permission first",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val intent = Intent(this, IslandService::class.java)

                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }

                Toast.makeText(
                    this,
                    "NOVA ISLAND ACTIVATED",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })

        root.addView(button("STOP NOVA ISLAND") {
            stopService(Intent(this, IslandService::class.java))
        })

        root.addView(button("DARK AMOLED MODE") {
            getSharedPreferences("nova", MODE_PRIVATE)
                .edit().putBoolean("amoled", true).apply()

            Toast.makeText(this, "AMOLED enabled", Toast.LENGTH_SHORT).show()
        })

        setContentView(root)
    }
}

class IslandService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var island: LinearLayout
    private lateinit var title: TextView
    private lateinit var details: TextView
    private lateinit var timerButton: TextView

    private var expanded = false
    private var battery = 0
    private var charging = false
    private var timerRunning = false

    private val handler = Handler(Looper.getMainLooper())
    private var remaining = 60

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("NOVA ISLAND")
            .setContentText("Your island is active")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        createIsland()
        registerBatteryReceiver()
        updateInformation()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL,
                "NOVA Island",
                NotificationManager.IMPORTANCE_LOW
            )

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun createIsland() {

        island = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(10), dp(18), dp(10))

            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(40).toFloat()
                setStroke(dp(1), Color.rgb(40, 40, 40))
            }
        }

        title = TextView(this).apply {
            text = "●  NOVA ISLAND"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        details = TextView(this).apply {
            text = "Welcome to NOVA"
            textSize = 11f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            visibility = View.GONE
        }

        timerButton = TextView(this).apply {
            text = "⏱ START TIMER"
            textSize = 12f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(8))
            visibility = View.GONE

            setOnClickListener {
                toggleTimer()
            }
        }

        val musicButton = TextView(this).apply {
            text = "♫ MUSIC PLAY/PAUSE"
            textSize = 12f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(8))
            visibility = View.GONE

            setOnClickListener {
                NotificationAccess.togglePlayback()
            }
        }

        island.addView(title)
        island.addView(details)
        island.addView(musicButton)
        island.addView(timerButton)

        island.setOnClickListener {
            toggleIsland()
        }

        val params = WindowManager.LayoutParams(
            dp(155),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(5)
        }

        wm.addView(island, params)

        musicButton.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                NotificationAccess.togglePlayback()
            }
            true
        }
    }

    private fun toggleIsland() {

        expanded = !expanded

        details.visibility =
            if (expanded) View.VISIBLE else View.GONE

        timerButton.visibility =
            if (expanded) View.VISIBLE else View.GONE

        island.getChildAt(2).visibility =
            if (expanded) View.VISIBLE else View.GONE

        title.text =
            if (expanded) "●  NOVA ISLAND" else "●  NOVA"

        val params = island.layoutParams

        params.width = if (expanded) dp(260) else dp(155)

        wm.updateViewLayout(island, params)

        island.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(250)
            .start()
    }

    private fun registerBatteryReceiver() {

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {

                if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return

                val level = intent.getIntExtra("level", 0)
                val scale = intent.getIntExtra("scale", 100)

                battery = if (scale > 0) {
                    level * 100 / scale
                } else 0

                charging = intent.getIntExtra(
                    "status",
                    -1
                ) in listOf(
                    2, 5
                )

                updateInformation()
            }
        }

        registerReceiver(
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        batteryReceiver = receiver
    }

    private var batteryReceiver: BroadcastReceiver? = null

    private fun updateInformation() {

        val chargeText =
            if (charging) "⚡ CHARGING" else "BATTERY"

        val music = NotificationAccess.latestNotification

        details.text = buildString {
            append("$chargeText • $battery%\n")

            append(
                music.ifEmpty {
                    "NOVA IS READY"
                }
            )

            if (timerRunning) {
                append("\nTIMER: ${remaining}s")
            }
        }
    }

    private fun toggleTimer() {

        if (timerRunning) {
            timerRunning = false
            handler.removeCallbacks(timerRunnable)
        } else {
            timerRunning = true
            remaining = 60
            handler.post(timerRunnable)
        }

        updateInformation()
    }

    private val timerRunnable = object : Runnable {
        override fun run() {

            if (!timerRunning) return

            remaining--

            if (remaining <= 0) {
                timerRunning = false

                val manager =
                    getSystemService(NOTIFICATION_SERVICE)
                            as NotificationManager

                manager.notify(
                    702,
                    Notification.Builder(this@IslandService, CHANNEL)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("NOVA TIMER")
                        .setContentText("Your timer has finished!")
                        .setAutoCancel(true)
                        .build()
                )
            } else {
                handler.postDelayed(this, 1000)
            }

            updateInformation()
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        handler.removeCallbacksAndMessages(null)

        batteryReceiver?.let {
            unregisterReceiver(it)
        }

        if (::island.isInitialized) {
            wm.removeView(island)
        }
    }
}

class NotificationAccess : NotificationListenerService() {

    companion object {

        var latestNotification = ""

        private var controller: MediaController? = null

        fun togglePlayback() {

            val c = controller ?: return

            val state = c.playbackState?.state

            if (
                state == PlaybackState.STATE_PLAYING ||
                state == PlaybackState.STATE_BUFFERING
            ) {
                c.transportControls.pause()
            } else {
                c.transportControls.play()
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        updateMedia()
    }

    override fun onNotificationPosted(
        sbn: StatusBarNotification?
    ) {
        super.onNotificationPosted(sbn)

        val notification = sbn?.notification ?: return

        val extras = notification.extras

        val title = extras.getCharSequence(
            Notification.EXTRA_TITLE
        )?.toString() ?: ""

        val text = extras.getCharSequence(
            Notification.EXTRA_TEXT
        )?.toString() ?: ""

        if (title.isNotBlank()) {
            latestNotification = "$title: $text"
        }

        updateMedia()
    }

    override fun onNotificationRemoved(
        sbn: StatusBarNotification?
    ) {
        super.onNotificationRemoved(sbn)
        updateMedia()
    }

    private fun updateMedia() {

        try {
            val manager =
                getSystemService(MEDIA_SESSION_SERVICE)
                        as MediaSessionManager

            val sessions = manager.getActiveSessions(
                ComponentName(this, NotificationAccess::class.java)
            )

            controller = sessions.firstOrNull()

            val metadata = controller?.metadata

            val song = metadata?.getString(
                MediaMetadata.METADATA_KEY_TITLE
            )

            val artist = metadata?.getString(
                MediaMetadata.METADATA_KEY_ARTIST
            )

            if (!song.isNullOrBlank()) {
                latestNotification =
                    "♫ $song${artist?.let { " — $it" } ?: ""}"
            }

        } catch (_: Exception) {
            controller = null
        }
    }
}
