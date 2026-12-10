package com.fabrice.carnetsante.ui

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.fabrice.carnetsante.security.Lock
import kotlinx.coroutines.delay

/** Écran de déverrouillage : code PIN, et empreinte si elle est activée. */
@Composable
fun Verrou(onDeverrouille: () -> Unit) {
    val context = LocalContext.current
    var saisie by remember { mutableStateOf("") }
    var erreur by remember { mutableStateOf<String?>(null) }
    val activite = context as? FragmentActivity
    val attendue = Lock.longueurPin(context).takeIf { it in 4..6 }
    // Blocage persistant après plusieurs codes faux : le compteur survit au redémarrage.
    val restant by produceState(initialValue = Lock.secondesRestantes(context)) {
        while (true) {
            value = Lock.secondesRestantes(context)
            delay(1_000)
        }
    }

    fun lancerEmpreinte() {
        if (!Lock.biometrieActive(context)) return
        val gestionnaire = activite?.let {
            BiometricManager.from(context).canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            ) == BiometricManager.BIOMETRIC_SUCCESS
        } ?: false
        if (!gestionnaire) return
        val prompt = BiometricPrompt(
            activite!!,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onDeverrouille()
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Carnet Santé")
                .setSubtitle("Déverrouiller avec l'empreinte")
                .setNegativeButtonText("Utiliser le code")
                .build()
        )
    }

    LaunchedEffect(Unit) { lancerEmpreinte() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(14.dp))
            Text("Carnet Santé", style = MaterialTheme.typography.headlineSmall)
            Text(
                if (attendue != null) "Code à $attendue chiffres" else "Code à 4 à 6 chiffres",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(6) { i ->
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(
                                if (i < saisie.length) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                CircleShape
                            )
                    )
                }
            }
            if (restant > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Trop d'essais. Réessaie dans $restant s.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else if (erreur != null) {
                Spacer(Modifier.height(12.dp))
                Text(erreur!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(26.dp))
            val touches = listOf("1","2","3","4","5","6","7","8","9","","0","⌫")
            touches.chunked(3).forEach { ligne ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ligne.forEach { t ->
                        if (t.isEmpty()) {
                            Spacer(Modifier.size(74.dp))
                        } else {
                            Surface(
                                onClick = {
                                    if (t == "⌫") {
                                        saisie = saisie.dropLast(1)
                                    } else if (restant > 0) {
                                        erreur = null
                                    } else {
                                        if (saisie.length < 6) saisie += t
                                        val doitVerifier = if (attendue != null) {
                                            saisie.length == attendue
                                        } else {
                                            saisie.length == 6
                                        }
                                        // PIN historique de longueur inconnue : on teste aussi
                                        // les longueurs intermédiaires, sans compter d'échec.
                                        val essaiIntermediaire = attendue == null && saisie.length in 4..5
                                        if (essaiIntermediaire && Lock.verifier(context, saisie, compterEchec = false)) {
                                            onDeverrouille()
                                        } else if (doitVerifier) {
                                            if (Lock.verifier(context, saisie)) {
                                                onDeverrouille()
                                            } else {
                                                erreur = if (Lock.secondesRestantes(context) > 0) null
                                                else "Code incorrect"
                                                saisie = ""
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(74.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    if (t == "⌫") Icon(Icons.Outlined.Backspace, null)
                                    else Text(t, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            if (Lock.biometrieActive(context)) {
                TextButton(onClick = { lancerEmpreinte() }) {
                    Icon(Icons.Outlined.Fingerprint, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Empreinte")
                }
            }
        }
    }
}
