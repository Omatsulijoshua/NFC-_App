package com.nfcbusinspector

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.nfcbusinspector.ui.navigation.NfcBusInspectorAppShell
import com.nfcbusinspector.ui.theme.NfcBusInspectorTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NfcBusInspectorTheme {
                NfcBusInspectorAppShell()
            }
        }
    }
}
