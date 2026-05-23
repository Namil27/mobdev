package io.github.mobdev

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import io.github.mobdev.ui.ChatApp
import io.github.mobdev.ui.theme.MobdevTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: ChatViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        viewModel = ViewModelProvider(
            this,
            ChatViewModel.Factory(application)
        )[ChatViewModel::class.java]

        setContent {
            MobdevTheme {
                BackHandler {
                    if (!viewModel.handleBack()) {
                        finish()
                    }
                }
                ChatApp(viewModel = viewModel)
            }
        }
    }
}
