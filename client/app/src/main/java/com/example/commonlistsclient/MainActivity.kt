package com.example.commonlistsclient

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.commonlistsclient.ui.navigation.CommonListsNavHost
import com.example.commonlistsclient.ui.theme.CommonListsClientTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CommonListsClientTheme {
                CommonListsNavHost()
            }
        }
    }
}
