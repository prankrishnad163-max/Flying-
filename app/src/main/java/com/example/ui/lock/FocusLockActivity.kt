package com.example.ui.lock

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MainActivity
import com.example.data.repository.RegainLocalRepository
import com.example.domain.RegaMood
import com.example.domain.TimeUtils
import com.example.domain.TimerMode
import com.example.ui.components.RegaMascot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RegainKrishnaTheme
import kotlinx.coroutines.delay

/**
 * Fullscreen Strict Focus Lock screen ("Hide Home Screen") with OnBackPressedCallback
 * blocking early exit while Strict Mode is active, while always preserving Emergency Dialer access.
 */
class FocusLockActivity : ComponentActivity() {
    private lateinit var repository: RegainLocalRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = RegainLocalRepository(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Intentionally block Back button during Strict Mode lock
            }
        })

        setContent {
            val userPrefs by repository.userPrefs.collectAsStateWithLifecycle(initialValue = com.example.data.local.UserPrefsState())
            val activeTimer by repository.activeTimer.collectAsStateWithLifecycle(initialValue = com.example.data.local.ActiveTimerSnapshot())
            var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

            LaunchedEffect(Unit) {
                while (true) {
                    nowMs = System.currentTimeMillis()
                    delay(1000L)
                }
            }

            LaunchedEffect(activeTimer.isRunning) {
                if (!activeTimer.isRunning) {
                    startActivity(Intent(this@FocusLockActivity, MainActivity::class.java))
                    finish()
                }
            }

            val elapsedMs = repository.computeActiveElapsedMs(activeTimer, nowMs)
            val displayMs = if (activeTimer.mode == TimerMode.STOPWATCH) {
                elapsedMs
            } else {
                (activeTimer.targetDurationMs - elapsedMs).coerceAtLeast(0L)
            }

            RegainKrishnaTheme(darkTheme = true, dynamicColor = userPrefs.useDynamicColor) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        RegaMascot(
                            mood = RegaMood.FOCUSED,
                            badgeName = userPrefs.selectedMascotBadge,
                            size = 120.dp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "STRICT FOCUS LOCK ENGAGED",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = TimeUtils.formatDurationHms(displayMs),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Stay with your books, ${userPrefs.userName}. Home & distracting apps auto-release when the timer reaches 00:00.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        Button(
                            onClick = {
                                startActivity(
                                    Intent(this@FocusLockActivity, MainActivity::class.java).apply {
                                        putExtra("route", "timer")
                                    }
                                )
                                finish()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("return_to_timer_button")
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text("Return to Study Timer")
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:")))
                            },
                            colors = ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("emergency_dialer_button")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Emergency Dialer")
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text("Emergency Phone / Dialer")
                        }
                    }
                }
            }
        }
    }
}
