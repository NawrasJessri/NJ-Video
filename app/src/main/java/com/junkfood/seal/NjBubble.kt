package com.junkfood.seal

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import kotlin.math.abs

/**
 * Schwebende Download-Blase (3.2.0, optional): Link kopieren → Blase antippen → Download startet.
 * Lange drücken: Video / Audio / Für Status. Nach unten auf ✕ ziehen: ausschalten.
 * (Android erlaubt Apps nicht, das Kopieren im Hintergrund zu bemerken – daher eine Blase zum Antippen.)
 */
class NjBubbleService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var menu: View? = null
    private var trash: View? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!canDraw(this)) {
            stopSelf()
            return
        }
        startInForeground()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            setEnabled(this, false)
            stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        listOf(bubble, menu, trash).forEach { v -> v?.let { runCatching { wm.removeView(it) } } }
        super.onDestroy()
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.nj_bubble_title), NotificationManager.IMPORTANCE_MIN))
        val stop = PendingIntent.getService(this, 1, Intent(this, NjBubbleService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_seal)
            .setContentTitle(getString(R.string.nj_bubble_title))
            .setContentText(getString(R.string.nj_bubble_running))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .addAction(0, getString(R.string.nj_bubble_hide), stop)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIF_ID, n)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun overlayParams(w: Int, h: Int) =
        WindowManager.LayoutParams(
            w, h,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        val size = dp(58)
        val icon = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher_round)
            elevation = dp(6).toFloat()
        }
        val frame = FrameLayout(this).apply { addView(icon, FrameLayout.LayoutParams(size, size)) }
        params = overlayParams(size, size).apply {
            x = X.getInt(resources.displayMetrics.widthPixels - size - dp(8))
            y = Y.getInt(resources.displayMetrics.heightPixels / 3)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var downAt = 0L
        var longDone = false
        val longPress = Runnable { longDone = true; toggleMenu() }
        frame.setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = params.x; startY = params.y
                    downAt = System.currentTimeMillis(); longDone = false
                    v.postDelayed(longPress, 550)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) {
                        v.removeCallbacks(longPress)
                        hideMenu()
                        showTrash(true)
                        params.x = startX + dx
                        params.y = startY + dy
                        runCatching { wm.updateViewLayout(v, params) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.removeCallbacks(longPress)
                    val moved = abs(e.rawX - downX) > dp(8) || abs(e.rawY - downY) > dp(8)
                    showTrash(false)
                    if (moved) {
                        if (e.rawY > resources.displayMetrics.heightPixels - dp(140) &&
                            abs(e.rawX - resources.displayMetrics.widthPixels / 2f) < dp(90)) {
                            setEnabled(this, false)
                            android.widget.Toast.makeText(this, R.string.nj_bubble_off, android.widget.Toast.LENGTH_SHORT).show()
                            stopSelf()
                        } else {
                            X.updateInt(params.x)
                            Y.updateInt(params.y)
                        }
                    } else if (!longDone && e.action == MotionEvent.ACTION_UP && System.currentTimeMillis() - downAt < 550) {
                        hideMenu()
                        launch(NjPasteActivity.MODE_VIDEO)
                    }
                }
            }
            true
        }
        bubble = frame
        wm.addView(frame, params)
    }

    private fun launch(mode: String) {
        runCatching {
            startActivity(
                Intent(this, NjPasteActivity::class.java)
                    .putExtra(NjPasteActivity.EXTRA_MODE, mode)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            )
        }
    }

    private fun pill(text: String, color: Int, onClick: () -> Unit) =
        TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(color) }
            elevation = dp(4).toFloat()
            setOnClickListener { hideMenu(); onClick() }
        }

    private fun toggleMenu() {
        if (menu != null) return hideMenu()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            listOf(
                Triple("🎬 " + getString(R.string.nj_video), 0xFF13A89E.toInt(), NjPasteActivity.MODE_VIDEO),
                Triple("🎵 " + getString(R.string.nj_audio), 0xFFE7A321.toInt(), NjPasteActivity.MODE_AUDIO),
                Triple("📱 " + getString(R.string.nj_share_status_label), 0xFF25D366.toInt(), NjPasteActivity.MODE_STATUS),
            ).forEach { (t, c, m) ->
                addView(pill(t, c) { launch(m) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6) })
            }
        }
        val p = overlayParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply {
            val left = params.x > resources.displayMetrics.widthPixels / 2
            x = if (left) (params.x - dp(170)).coerceAtLeast(0) else params.x + dp(64)
            y = params.y
        }
        menu = box
        runCatching { wm.addView(box, p) }
        box.postDelayed({ hideMenu() }, 6000)
    }

    private fun hideMenu() {
        menu?.let { runCatching { wm.removeView(it) } }
        menu = null
    }

    private fun showTrash(show: Boolean) {
        if (show && trash == null) {
            val t = TextView(this).apply {
                text = "✕"
                textSize = 24f
                gravity = Gravity.CENTER
                setTextColor(0xFFFFFFFF.toInt())
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xCCE0426B.toInt()) }
            }
            val s = dp(64)
            val p = overlayParams(s, s).apply {
                x = resources.displayMetrics.widthPixels / 2 - s / 2
                y = resources.displayMetrics.heightPixels - dp(130)
            }
            trash = t
            runCatching { wm.addView(t, p) }
        } else if (!show) {
            trash?.let { runCatching { wm.removeView(it) } }
            trash = null
        }
    }

    companion object {
        private const val CHANNEL = "nj_bubble"
        private const val NOTIF_ID = 4711
        private const val ACTION_STOP = "nj_bubble_stop"
        private const val ON = "nj_bubble_on"
        private const val X = "nj_bubble_x"
        private const val Y = "nj_bubble_y"

        fun canDraw(context: Context) = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(context)

        fun enabled() = runCatching { ON.getBoolean(false) }.getOrDefault(false)

        fun setEnabled(context: Context, on: Boolean) {
            ON.updateBoolean(on)
            val i = Intent(context, NjBubbleService::class.java)
            if (on && canDraw(context)) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
                }
            } else if (!on) context.stopService(i)
        }

        /** Öffnet die Android-Einstellung „Über anderen Apps einblenden“. */
        fun requestPermission(context: Context) {
            if (Build.VERSION.SDK_INT >= 23)
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
        }

        /** Beim App-Start: Blase wieder einschalten, falls gewünscht. */
        fun restore(context: Context) {
            if (enabled() && canDraw(context)) setEnabled(context, true)
        }
    }
}
