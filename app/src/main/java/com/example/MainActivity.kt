package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CashBookRepository
import com.example.ui.CashBookViewModel
import com.example.ui.MainAppScaffold
import com.example.ui.theme.CashBookTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      CashBookTheme {
        AppRoot()
      }
    }
  }
}

@Composable
fun AppRoot() {
  val viewModel: CashBookViewModel =
    viewModel(
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            CashBookViewModel(CashBookRepository(app))
          }
        },
    )

  val pinEnabled by viewModel.pinEnabled.collectAsStateWithLifecycle()
  var unlockedInSession by rememberSaveable { mutableStateOf(false) }

  if (pinEnabled && !unlockedInSession) {
    PinLockScreen(
      onVerifyPin = { pin -> viewModel.verifyAppPin(pin) },
      onUnlocked = { unlockedInSession = true },
    )
  } else {
    MainAppScaffold(viewModel = viewModel)
  }
}

@Composable
private fun PinLockScreen(
  onVerifyPin: suspend (String) -> Boolean,
  onUnlocked: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var entered by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  fun submitIfReady(nextPin: String) {
    if (nextPin.length == 4) {
      scope.launch {
        if (onVerifyPin(nextPin)) {
          errorText = null
          onUnlocked()
        } else {
          entered = ""
          errorText = "Incorrect 4-digit PIN. Please try again."
        }
      }
    }
  }

  Surface(
    modifier = Modifier.fillMaxSize().testTag("pin_lock_screen"),
    color = MaterialTheme.colorScheme.background,
  ) {
    Box(
      modifier = Modifier.fillMaxSize().padding(24.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 360.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Box(
          modifier =
            Modifier.size(64.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = "App Locked",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
          )
        }
        Text(
          text = "Enter App PIN",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "CashBook Pro is protected by your optional device PIN.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          repeat(4) { idx ->
            val filled = idx < entered.length
            Surface(
              modifier = Modifier.size(20.dp),
              shape = CircleShape,
              color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
              border = BorderStroke(
                width = 2.dp,
                color = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
              ),
            ) {}
          }
        }

        if (errorText != null) {
          Text(
            text = errorText ?: "",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
          )
        } else {
          Spacer(modifier = Modifier.height(16.dp))
        }

        val rows = listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9"),
        )
        rows.forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            row.forEach { digit ->
              OutlinedButton(
                onClick = {
                  if (entered.length < 4) {
                    val next = entered + digit
                    entered = next
                    errorText = null
                    submitIfReady(next)
                  }
                },
                shape = CircleShape,
                modifier = Modifier.size(72.dp).testTag("pin_key_$digit"),
              ) {
                Text(digit, style = MaterialTheme.typography.titleLarge)
              }
            }
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
          OutlinedButton(
            onClick = {
              entered = ""
              errorText = null
            },
            shape = CircleShape,
            modifier = Modifier.size(72.dp),
          ) {
            Text("C", style = MaterialTheme.typography.titleMedium)
          }
          OutlinedButton(
            onClick = {
              if (entered.length < 4) {
                val next = entered + "0"
                entered = next
                errorText = null
                submitIfReady(next)
              }
            },
            shape = CircleShape,
            modifier = Modifier.size(72.dp).testTag("pin_key_0"),
          ) {
            Text("0", style = MaterialTheme.typography.titleLarge)
          }
          Button(
            onClick = {
              if (entered.isNotEmpty()) {
                entered = entered.dropLast(1)
              }
            },
            shape = CircleShape,
            modifier = Modifier.size(72.dp).testTag("pin_key_backspace"),
          ) {
            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
          }
        }
      }
    }
  }
}
