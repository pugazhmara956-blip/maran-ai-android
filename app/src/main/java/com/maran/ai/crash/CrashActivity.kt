package com.maran.ai.crash

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.maran.ai.ui.MainActivity

/**
 * CrashActivity: Dedicated diagnostic activity that runs in an isolated process (:crash).
 * Renders the full crash report with zero external layout or framework dependencies,
 * allowing Maran to inspect, copy, or share the exact error stack trace.
 */
class CrashActivity : Activity() {

    companion object {
        const val EXTRA_CRASH_TRACE = "extra_crash_trace"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashDetails = intent.getStringExtra(EXTRA_CRASH_TRACE)
            ?: CrashLogger.getLastCrash(this)
            ?: "No crash stack trace available."

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121212"))
            setPadding(32, 48, 32, 48)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // Header Title
        val titleView = TextView(this).apply {
            text = "MARAN AI Crash Diagnostic"
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#FF5252"))
            setPadding(0, 0, 0, 12)
        }
        rootLayout.addView(titleView)

        // Subtitle
        val subtitleView = TextView(this).apply {
            text = "MARAN AI intercepted an unhandled exception. The full crash report is displayed below:"
            textSize = 14f
            setTextColor(Color.parseColor("#CCCCCC"))
            setPadding(0, 0, 0, 24)
        }
        rootLayout.addView(subtitleView)

        // Button Bar
        val buttonBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 24)
        }

        val copyButton = Button(this).apply {
            text = "Copy Log"
            setBackgroundColor(Color.parseColor("#333333"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("MARAN AI Crash Log", crashDetails)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this@CrashActivity, "Crash log copied to clipboard!", Toast.LENGTH_SHORT).show()
            }
        }
        val copyParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = 16
        }
        buttonBar.addView(copyButton, copyParams)

        val shareButton = Button(this).apply {
            text = "Share"
            setBackgroundColor(Color.parseColor("#1976D2"))
            setTextColor(Color.WHITE)
            setOnClickListener {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "MARAN AI Crash Report")
                    putExtra(Intent.EXTRA_TEXT, crashDetails)
                }
                startActivity(Intent.createChooser(shareIntent, "Share Crash Report"))
            }
        }
        val shareParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = 16
        }
        buttonBar.addView(shareButton, shareParams)

        val restartButton = Button(this).apply {
            text = "Restart App"
            setBackgroundColor(Color.parseColor("#00E676"))
            setTextColor(Color.BLACK)
            setOnClickListener {
                CrashLogger.clearLastCrash(this@CrashActivity)
                val intent = Intent(this@CrashActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
                finish()
            }
        }
        val restartParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        buttonBar.addView(restartButton, restartParams)

        rootLayout.addView(buttonBar)

        // Scrollable Stack Trace
        val scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.parseColor("#1E1E1E"))
            setPadding(24, 24, 24, 24)
        }

        val logView = TextView(this).apply {
            text = crashDetails
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#80D8FF"))
            setTextIsSelectable(true)
        }
        scrollView.addView(logView)
        rootLayout.addView(scrollView)

        setContentView(rootLayout)
    }
}
