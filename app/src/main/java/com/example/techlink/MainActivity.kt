package com.example.techlink // Déclaration du package

import android.os.Bundle // Importation de Bundle pour l'activité
import androidx.activity.ComponentActivity // Importation de ComponentActivity
import androidx.activity.compose.setContent // Importation de setContent pour Compose
import androidx.compose.material3.* // Importation des composants Material3
import androidx.compose.runtime.* // Importation des fonctions Compose runtime
import androidx.navigation.compose.NavHost // Importation de NavHost pour la navigation
import androidx.navigation.compose.composable // Importation de composable pour la navigation
import androidx.navigation.compose.rememberNavController // Importation du contrôleur de navigation
import com.example.techlink.ui.ObjectDetectionScreen // Importation de l'écran de détection d'objets
import com.example.techlink.ui.VideoCallScreen // Importation de l'écran d'appel vidéo
import io.getstream.video.android.core.StreamVideo // Importation de StreamVideo
import io.getstream.video.android.core.StreamVideoBuilder // Importation de StreamVideoBuilder
import io.getstream.video.android.core.GEO // Importation de la géolocalisation
import io.getstream.video.android.model.User // Importation du modèle User
import android.Manifest // Importation de la permission caméra
import android.content.pm.PackageManager // Importation du gestionnaire de permissions
import androidx.core.app.ActivityCompat // Importation d'ActivityCompat
import androidx.core.content.ContextCompat // Importation de ContextCompat
import com.example.techlink.ui.theme.TechLinkTheme // Importation du thème personnalisé

class MainActivity : ComponentActivity() { // Déclaration de l'activité principale
    private lateinit var client: StreamVideo // Déclaration du client StreamVideo

    override fun onCreate(savedInstanceState: Bundle?) { // Méthode appelée à la création de l'activité
        super.onCreate(savedInstanceState) // Appel du parent
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // Garde l'écran allumé

        val user = User( // Création d'un utilisateur
            id = "test-user", // Identifiant utilisateur
            name = "technicien", // Nom de l'utilisateur
            image = "https://bit.ly/2TIt8NR" // URL de l'image utilisateur
        )

        client = StreamVideoBuilder( // Construction du client StreamVideo
            context = applicationContext, // Contexte de l'application
            apiKey = "vc9t99jgc6cm", // Clé API
            geo = GEO.GlobalEdgeNetwork, // Réseau global
            user = user, // Utilisateur
            token = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJyZXNvdXJjZSI6ImFuYWx5dGljcyIsImFjdGlvbiI6IioiLCJ1c2VyX2lkIjoiKiJ9.lFsHtAalENLkiy136al_pDXVS4AtJtdt7nuYo4C7RVU" // Jeton d'accès
        ).build() // Construction du client

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) // Vérifie la permission caméra
            != PackageManager.PERMISSION_GRANTED // Si non accordée
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 101) // Demande la permission
        }

        setContent { // Définit le contenu de l'activité avec Compose
            TechLinkTheme { // Applique le thème personnalisé
                val navController = rememberNavController() // Crée le contrôleur de navigation
                NavHost(navController = navController, startDestination = "video_call") { // Hôte de navigation
                    composable("video_call") { // Route pour l'appel vidéo
                        VideoCallScreen(client = client, navController = navController) // Affiche l'écran d'appel vidéo
                    }
                    composable("object_detection") { // Route pour la détection d'objets
                        ObjectDetectionScreen(navController = navController) // Affiche l'écran de détection d'objets
                    }
                }
            }
        }

    }
}
