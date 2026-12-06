package fr.pepsfood.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import net.openid.appauth.*

@Composable
fun OidcSignIn(connected: (String) -> Unit, failed: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val service = remember { AuthorizationService(context) }
    DisposableEffect(service) { onDispose { service.dispose() } }
    var flow by rememberSaveable { mutableStateOf("") }
    var expected by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            activity ->
            val result = activity.data?.let(AuthorizationResponse::fromIntent)
            if (
                result == null || flow.isBlank() || expected.isBlank() || result.state != expected
            ) {
                busy = false
                failed("Connexion annulée ou réponse inattendue.")
            } else
                service.performTokenRequest(result.createTokenExchangeRequest()) { tokens, _ ->
                    val idToken = tokens?.idToken
                    if (idToken == null) {
                        busy = false
                        failed("Le fournisseur n’a pas confirmé votre identité.")
                    } else
                        scope.launch {
                            try {
                                connected(FoodStore.get(context).finishOidc(flow, idToken))
                            } catch (e: Exception) {
                                failed(e.localizedMessage.orEmpty())
                            } finally {
                                busy = false
                                flow = ""
                                expected = ""
                            }
                        }
                }
        }
    OutlinedButton(
        enabled = !busy,
        onClick = {
            busy = true
            scope.launch {
                try {
                    val start = FoodStore.get(context).startOidc()
                    val issuer = Uri.parse(start.getString("issuer"))
                    require(issuer.scheme == "https")
                    AuthorizationServiceConfiguration.fetchFromIssuer(issuer) { config, error ->
                        if (error != null || config == null) {
                            busy = false
                            failed("Fournisseur PepsID indisponible.")
                        } else
                            try {
                                flow = start.getString("flow")
                                val request =
                                    AuthorizationRequest.Builder(
                                            config,
                                            start.getString("clientId"),
                                            ResponseTypeValues.CODE,
                                            Uri.parse(context.packageName + "://signin/callback"),
                                        )
                                        .setScope("openid")
                                        .setNonce(start.getString("nonce"))
                                        .build()
                                check(request.codeVerifierChallengeMethod == "S256")
                                expected = requireNotNull(request.state)
                                launcher.launch(service.getAuthorizationRequestIntent(request))
                            } catch (e: Exception) {
                                busy = false
                                failed("Impossible d’ouvrir la connexion sécurisée.")
                            }
                    }
                } catch (e: Exception) {
                    busy = false
                    failed(e.localizedMessage.orEmpty())
                }
            }
        },
    ) {
        Text("Continuer avec PepsID")
    }
}
