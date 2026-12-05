package com.fabrice.carnetsante

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.fabrice.carnetsante.ui.Racine
import com.fabrice.carnetsante.ui.theme.CarnetTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CarnetTheme { Racine() }
        }
    }
}
