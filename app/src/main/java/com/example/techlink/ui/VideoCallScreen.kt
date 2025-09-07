package com.example.techlink.ui // Déclaration du package

import android.widget.Toast // Importation de Toast pour afficher des messages
import androidx.compose.foundation.Image // Importation d'Image pour afficher des images
import androidx.compose.foundation.layout.* // Importation des layouts Compose
import androidx.compose.material3.* // Importation des composants Material3
import androidx.compose.runtime.* // Importation des fonctions Compose runtime
import androidx.compose.ui.Alignment // Importation de l'alignement Compose
import androidx.compose.ui.Modifier // Importation du modificateur Compose
import androidx.compose.ui.platform.LocalContext // Importation du contexte local Compose
import androidx.compose.ui.res.painterResource // Importation de painterResource pour charger des images
import androidx.compose.ui.text.input.TextFieldValue // Importation de TextFieldValue pour les champs de texte
import androidx.compose.ui.unit.dp // Importation de l'unité dp Compose
import androidx.navigation.NavController // Importation du contrôleur de navigation
import com.example.techlink.R // Importation des ressources
import io.getstream.video.android.compose.permission.LaunchCallPermissions // Importation de la gestion des permissions d'appel
import io.getstream.video.android.compose.theme.VideoTheme // Importation du thème vidéo
import io.getstream.video.android.compose.ui.components.call.activecall.CallContent // Importation du contenu d'appel vidéo
import io.getstream.video.android.core.Call // Importation de la classe Call
import io.getstream.video.android.core.StreamVideo // Importation de la classe StreamVideo
import kotlinx.coroutines.CoroutineScope // Importation de CoroutineScope
import kotlinx.coroutines.Dispatchers // Importation de Dispatchers
import kotlinx.coroutines.launch // Importation de launch pour lancer des coroutines

@Composable
fun VideoCallScreen(client: StreamVideo, navController: NavController) { // Composable principal pour l'écran d'appel vidéo
    val context = LocalContext.current // Récupère le contexte local
    var callId by remember { mutableStateOf(TextFieldValue("")) } // Champ pour l'ID de l'appel
    var isInCall by remember { mutableStateOf(false) } // Indique si l'utilisateur est en appel
    var currentCall by remember { mutableStateOf<Call?>(null) } // Stocke l'appel en cours

    Box(modifier = Modifier.fillMaxSize()) { // Boîte englobante plein écran

        // ✅ Contenu principal centré
        Column(
            modifier = Modifier
                .fillMaxSize() // Prend toute la taille disponible
                .padding(horizontal = 24.dp), // Ajoute une marge horizontale
            verticalArrangement = Arrangement.Center, // Centre verticalement
            horizontalAlignment = Alignment.CenterHorizontally // Centre horizontalement
        ) {
            if (!isInCall) { // Si l'utilisateur n'est pas en appel
                Image(
                    painter = painterResource(id = R.mipmap.ic_settings_video), // Affiche une illustration
                    contentDescription = "Illustration", // Description de l'image
                    modifier = Modifier
                        .size(260.dp) // Taille de l'image
                )

                Spacer(modifier = Modifier.height(24.dp)) // Espace vertical

                TextField(
                    value = callId, // Valeur du champ texte
                    onValueChange = { callId = it }, // Mise à jour de la valeur
                    label = { Text("Enter Call ID") }, // Label du champ
                    modifier = Modifier.fillMaxWidth() // Prend toute la largeur
                )

                Spacer(modifier = Modifier.height(16.dp)) // Espace vertical

                Button(
                    onClick = { // Action lors du clic sur le bouton
                        if (callId.text.isNotEmpty()) { // Vérifie que l'ID n'est pas vide
                            val newCall = client.call("default", callId.text) // Crée un nouvel appel
                            currentCall = newCall // Met à jour l'appel courant
                            CoroutineScope(Dispatchers.Main).launch { // Lance une coroutine sur le thread principal
                                val result = newCall.join(create = true) // Rejoint ou crée l'appel
                                result
                                    .onSuccess { isInCall = true } // Passe en mode appel si succès
                                    .onError {
                                        Toast.makeText(
                                            context,
                                            "Error: ${it.message}", // Affiche une erreur si échec
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth() // Prend toute la largeur
                ) {
                    Text("Join Meeting") // Texte du bouton
                }

                Spacer(modifier = Modifier.height(16.dp)) // Espace vertical

                Button(
                    onClick = { navController.navigate("object_detection") }, // Navigue vers l'écran de détection d'objets
                    modifier = Modifier.fillMaxWidth() // Prend toute la largeur
                ) {
                    Text("Detect Objects") // Texte du bouton
                }
            } else { // Si l'utilisateur est en appel
                currentCall?.let { call -> // Si un appel courant existe
                    LaunchCallPermissions(call = call) // Lance la gestion des permissions
                    VideoTheme { // Applique le thème vidéo
                        Surface(modifier = Modifier.fillMaxSize()) { // Surface plein écran
                            CallContent(
                                modifier = Modifier.fillMaxSize(), // Prend toute la taille
                                call = call, // Passe l'appel courant
                                onBackPressed = { // Action lors du retour
                                    CoroutineScope(Dispatchers.Main).launch { // Lance une coroutine
                                        call.leave() // Quitte l'appel
                                        isInCall = false // Met à jour l'état
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
