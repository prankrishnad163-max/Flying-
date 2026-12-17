package com.example.ui.lock

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.MainActivity
import com.example.data.repository.RegainLocalRepository
import com.example.domain.RegaMood
import com.example.ui.components.RegaMascot
import com.example.ui.theme.RegainKrishnaTheme
import kotlinx.coroutines.launch

/**
 * Mindful Time-Check Pop-Up shown when opening a daily-limited app outside Strict Focus.
 * Lets Krishna pick 1 / 2 / 5 / 10 min micro-timer or Go Back to Studying.
 */
class MindfulPromptActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        val appName = intent.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { "this app" }
        val limitExceeded = intent.getBooleanExtra(EXTRA_LIMIT_EXCEEDED, false)
        val repository = RegainLocalRepository(this)

        setContent {
            val scope = rememberCoroutineScope()
            RegainKrishnaTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Card(
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                RegaMascot(
                                    mood = if (limitExceeded) RegaMood.WARNING else RegaMood.IDLE,
                                    badgeName = "Scholar",
                                    size = 96.dp
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (limitExceeded) {
                                        "$appName Daily Limit Reached"
                                    } else {
                                        "How much time do you need right now?"
                                    },
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (limitExceeded) {
                                        "Strict App Limit Lock is active. Redirecting back to your focus desk keeps today's streak intact."
                                    } else {
                                        "Opening $appName consciously keeps mindless scrolling out of your exam prep."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(20.dp))

                                if (!limitExceeded) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        listOf(1, 2, 5, 10).forEach { mins ->
                                            OutlinedButton(
                                                onClick = {
                                                    scope.launch {
                                                        repository.grantMindfulUnlock(pkg, mins)
                                                        finish()
                                                    }
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("mindful_${mins}m_button")
                                            ) {
                                                Text("$mins min")
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                Button(
                                    onClick = {
                                        startActivity(
                                            Intent(this@MindfulPromptActivity, MainActivity::class.java).apply {
                                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                            }
                                        )
                                        finish()
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("go_back_to_studying_button")
                                ) {
                                    Text("Go Back to Studying")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_LIMIT_EXCEEDED = "extra_limit_exceeded"
    }
}
