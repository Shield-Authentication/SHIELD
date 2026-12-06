package com.group20.shield

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import com.group20.shield.ui.ShieldRoot
import com.group20.shield.ui.ShieldTheme

/**
 * FragmentActivity (not just ComponentActivity) because BiometricPrompt needs a
 * fragment host.
 */
class MainActivity : FragmentActivity() {

    private val viewModel: ShieldViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShieldTheme {
                ShieldRoot(viewModel)
            }
        }
    }
}
