package com.zuzamedia.lonative

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.zuzamedia.lonative.ui.LoApp
import com.zuzamedia.lonative.ui.LoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Things that arrive from outside the app: shared text, the quick-add shortcut, a reminder tap. */
object Incoming {
    val share = mutableStateOf<String?>(null)
    val quickAdd = mutableStateOf(false)
    val openTask = mutableStateOf<String?>(null)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        handle(intent)
        setContent { LoTheme { LoApp() } }

        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }

        // Keep in step with the web app: sync on open and every 30 seconds while visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    Store.sync()
                    delay(30_000)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(i: Intent?) {
        if (i == null) return
        when {
            i.action == Intent.ACTION_SEND && i.type?.startsWith("text/") == true -> {
                val subject = i.getStringExtra(Intent.EXTRA_SUBJECT) ?: ""
                val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: ""
                val joined = listOf(subject, text).filter { it.isNotBlank() }.joinToString(" — ")
                if (joined.isNotBlank()) Incoming.share.value = joined
            }
            i.action == Platform.ACTION_QUICK_ADD -> Incoming.quickAdd.value = true
            i.getStringExtra("openTask") != null -> Incoming.openTask.value = i.getStringExtra("openTask")
        }
    }
}
