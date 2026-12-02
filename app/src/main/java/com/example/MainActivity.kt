package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MusyawarahAppRoot
import com.example.ui.MusyawarahViewModel
import com.example.ui.theme.MusyawarahTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MusyawarahTheme {
                val viewModel: MusyawarahViewModel = viewModel(
                    factory = MusyawarahViewModel.Factory(application)
                )
                MusyawarahAppRoot(viewModel = viewModel)
            }
        }
    }
}
