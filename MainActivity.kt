package com.nova.island

import android.app.*
import android.os.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.view.*
import android.widget.*
import android.graphics.*
import android.view.animation.*

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(30, 30, 30, 30)
            setBackgroundColor(Color.rgb(8, 8, 8))
        }

        val title = TextView(this).apply {
            text = "NOVA ISLAND"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "A little island. A bigger experience."
            textSize = 14f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
        }

        val button = Button(this).apply {
            text = "ACTIVATE NOVA"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    startService(
                        Intent(this@MainActivity, IslandService::class.java)
                    )
                    Toast.makeText(
                        this@MainActivity,
                        "NOVA ISLAND ACTIVATED",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        layout.addView(title)
        layout.addView(subtitle)

        layout.addView(button)

        setContentView(layout)
    }
}

class IslandService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var island: LinearLayout
    private lateinit var label: TextView

    private var expanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (::island.isInitialized) return START_STICKY

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        island = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(22, 12, 22, 12)

            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = 100f
                setStroke(2, Color.rgb(35, 35, 35))
            }
        }

        label = TextView(this).apply {
            text = "●  NOVA ISLAND"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        island.addView(label)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            48.dp(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 8.dp()
        }

        island.setOnClickListener {
            toggleIsland()
        }

        windowManager.addView(island, params)

        return START_STICKY
    }

    private fun toggleIsland() {

        expanded = !expanded

        label.text = if (expanded) {
            "♫  NOW PLAYING     •     NOVA"
        } else {
            "●  NOVA ISLAND"
        }

        val width = if (expanded) 250.dp() else 150.dp()

        island.animate()
            .scaleX(if (expanded) 1.08f else 1f)
            .scaleY(if (expanded) 1.08f else 1f)
            .setDuration(250)
            .start()

        val params = island.layoutParams
        params.width = width
        windowManager.updateViewLayout(island, params)
    }

    override fun onDestroy() {
        super.onDestroy()

        if (::island.isInitialized) {
            windowManager.removeView(island)
        }
    }

    private fun Int.dp(): Int =
        (this * resources.displayMetrics.density).toInt()
}
