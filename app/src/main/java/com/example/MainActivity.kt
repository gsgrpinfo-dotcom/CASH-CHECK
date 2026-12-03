
package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CashBookRepository
import com.example.ui.CashBookViewModel
import com.example.ui.MainAppScaffold
import com.example.ui.theme.CashBookTheme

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

@androidx.compose.runtime.Composable
fun AppRoot() {
    val viewModel: CashBookViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                CashBookViewModel(CashBookRepository(app))
            }
        }
    )

    MainAppScaffold(viewModel = viewModel)
}
