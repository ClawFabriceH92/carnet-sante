package com.fabrice.carnetsante

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.fabrice.carnetsante.ui.Racine
import com.fabrice.carnetsante.ui.theme.CarnetTheme

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Aucune capture d'écran ni vignette dans les applications récentes :
        // les écrans affichent des analyses et des crises, même app verrouillée.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        enableEdgeToEdge()
        setContent {
            CarnetTheme { Racine() }
        }
    }
}
