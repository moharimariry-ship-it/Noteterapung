package com.example.notaterapung

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        setContentView(Button(this).apply {
            text = "Buka Nota Terapung"
            setOnClickListener {
                if (Settings.canDrawOverlays(context)) {
                    startForegroundService(Intent(context, NoteService::class.java))
                    moveTaskToBack(true)
                } else {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")))
                }
            }
        })
    }
}

class NoteService : Service() {
    private var root: View? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val channel = NotificationChannel("nota", "Nota", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        startForeground(1, Notification.Builder(this, "nota")
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("Nota Terapung aktif")
            .build())
        if (root == null) showNote()
        return START_NOT_STICKY
    }

    private fun showNote() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dp = resources.displayMetrics.density
        val width = (280 * dp).toInt()
        val params = WindowManager.LayoutParams(
            width, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 40; y = 200 }

        val prefs = getSharedPreferences("nota", MODE_PRIVATE)
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager

        val note = EditText(this).apply {
            setText(prefs.getString("text", ""))
            hint = "Taip di sini..."
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            gravity = Gravity.TOP
            minLines = 6
            maxLines = 10
        }
        note.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) {
                prefs.edit().putString("text", e.toString()).apply()
            }
            override fun beforeTextChanged(c: CharSequence?, a: Int, b: Int, d: Int) {}
            override fun onTextChanged(c: CharSequence?, a: Int, b: Int, d: Int) {}
        })

        fun button(label: String, action: () -> Unit) = Button(this).apply {
            text = label
            setOnClickListener { action() }
        }

        val buttons = LinearLayout(this).apply {
            addView(button("Tampal") {
                val clip = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this@NoteService)
                if (clip != null) {
                    val at = note.selectionEnd.coerceAtLeast(0)
                    note.text.insert(at, clip)
                }
            })
            addView(button("Salin semua") {
                clipboard.setPrimaryClip(ClipData.newPlainText("nota", note.text.toString()))
                Toast.makeText(this@NoteService, "Disalin", Toast.LENGTH_SHORT).show()
            })
        }

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(buttons)
            addView(note)
        }

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(255, 245, 180))
        }

        val title = TextView(this).apply {
            text = "≡ Nota"
            textSize = 18f
            setTextColor(Color.BLACK)
            setPadding(24, 24, 24, 24); minWidth = (100 * dp).toInt()
        }

        val minimize = button("–") {
            val hide = body.visibility == View.VISIBLE
            body.visibility = if (hide) View.GONE else View.VISIBLE
            params.width = if (hide) WindowManager.LayoutParams.WRAP_CONTENT else width
            params.flags = if (hide) WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                else WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            wm.updateViewLayout(box, params)
        }

        val header = LinearLayout(this).apply {
            addView(title)
            addView(minimize)
            addView(button("X") { stopSelf() })
        }
        box.addView(header)
        box.addView(body)

        var startX = 0f
        var startY = 0f
        title.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) {
                startX = e.rawX - params.x
                startY = e.rawY - params.y
            } else if (e.action == MotionEvent.ACTION_MOVE) {
                params.x = (e.rawX - startX).toInt()
                params.y = (e.rawY - startY).toInt()
                wm.updateViewLayout(box, params)
            }
            true
        }

        wm.addView(box, params)
        root = box
    }

    override fun onDestroy() {
        root?.let { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) }
        root = null
        super.onDestroy()
    }
}
