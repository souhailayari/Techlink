package com.example.techlink.ui // Déclaration du package

import android.Manifest // Importation de la permission caméra
import android.content.Context // Importation du contexte Android
import android.content.pm.PackageManager // Importation du gestionnaire de permissions
import android.graphics.* // Importation des classes graphiques Android
import android.media.Image // Importation de la classe Image
import android.view.ViewGroup // Importation de ViewGroup
import androidx.camera.core.* // Importation des composants CameraX
import androidx.camera.lifecycle.ProcessCameraProvider // Fournisseur de caméra lié au cycle de vie
import androidx.camera.view.PreviewView // Vue de prévisualisation CameraX
import androidx.compose.foundation.Canvas // Importation de Canvas Compose
import androidx.compose.foundation.layout.* // Importation des layouts Compose
import androidx.compose.material.icons.Icons // Importation des icônes Material
import androidx.compose.material.icons.automirrored.filled.ArrowBack // Importation de l'icône de retour
import androidx.compose.material3.* // Importation des composants Material3
import androidx.compose.runtime.* // Importation des fonctions Compose runtime
import androidx.compose.ui.Alignment // Importation de l'alignement Compose
import androidx.compose.ui.Modifier // Importation du modificateur Compose
import androidx.compose.ui.geometry.Offset // Importation d'Offset Compose
import androidx.compose.ui.graphics.Color // Importation de la couleur Compose
import androidx.compose.ui.graphics.nativeCanvas // Importation de nativeCanvas Compose
import androidx.compose.ui.platform.LocalContext // Importation du contexte local Compose
import androidx.compose.ui.unit.dp // Importation de l'unité dp Compose
import androidx.compose.ui.viewinterop.AndroidView // Importation de l'interopérabilité AndroidView
import androidx.core.app.ActivityCompat // Importation d'ActivityCompat
import androidx.core.content.ContextCompat // Importation de ContextCompat
import androidx.lifecycle.LifecycleOwner // Importation de LifecycleOwner
import androidx.navigation.NavController // Importation du contrôleur de navigation
import com.example.techlink.ml.SsdMobilenetV11Metadata1 // Importation du modèle ML
import org.tensorflow.lite.support.common.FileUtil // Importation de FileUtil TFLite
import org.tensorflow.lite.support.image.ImageProcessor // Importation d'ImageProcessor TFLite
import org.tensorflow.lite.support.image.TensorImage // Importation de TensorImage TFLite
import org.tensorflow.lite.support.image.ops.ResizeOp // Importation de ResizeOp TFLite
import java.io.ByteArrayOutputStream // Importation de ByteArrayOutputStream
import java.util.concurrent.Executors // Importation d'Executors
import kotlin.random.Random // Importation de Random

val labelColorMap = mutableMapOf<String, Color>() // Map pour stocker les couleurs des labels

fun getRandomColorForLabel(label: String): Color { // Fonction pour obtenir une couleur aléatoire pour un label
    return labelColorMap.getOrPut(label) { // Retourne la couleur existante ou en génère une nouvelle
        Color(Random.nextFloat(), Random.nextFloat(), Random.nextFloat(), 1f) // Génère une couleur RGBA aléatoire
    }
}

fun computeIoU(boxA: RectF, boxB: RectF): Float { // Calcule l'Intersection over Union entre deux rectangles
    val intersect = RectF() // Rectangle d'intersection
    val intersectExists = intersect.setIntersect(boxA, boxB) // Vérifie l'intersection
    if (!intersectExists) return 0f // Retourne 0 si pas d'intersection
    val intersectArea = intersect.width() * intersect.height() // Aire d'intersection
    val unionArea = boxA.width() * boxA.height() + boxB.width() * boxB.height() - intersectArea // Aire d'union
    return if (unionArea <= 0f) 0f else intersectArea / unionArea // Retourne le ratio IoU
}

fun nonMaxSuppression( // Applique la suppression non maximale sur les boîtes détectées
    boxes: List<RectF>, // Liste des boîtes
    scores: List<Float>, // Liste des scores
    threshold: Float = 0.5f // Seuil d'IoU
): List<Int> {
    val picked = mutableListOf<Int>() // Indices des boîtes retenues
    val sortedIndices = scores.indices.sortedByDescending { scores[it] } // Trie les indices par score décroissant
    val suppressed = BooleanArray(scores.size) // Tableau pour marquer les boîtes supprimées

    for (i in sortedIndices) { // Parcourt les indices triés
        if (suppressed[i]) continue // Ignore si déjà supprimé
        picked.add(i) // Ajoute l'indice retenu
        for (j in sortedIndices) { // Parcourt à nouveau pour suppression
            if (i == j || suppressed[j]) continue // Ignore soi-même ou déjà supprimé
            val iou = computeIoU(boxes[i], boxes[j]) // Calcule l'IoU
            if (iou > threshold) suppressed[j] = true // Supprime si IoU trop élevé
        }
    }
    return picked // Retourne les indices retenus
}

@Composable
fun ObjectDetectionScreen(navController: NavController) { // Composable principal pour la détection d'objets
    val context = LocalContext.current // Récupère le contexte local
    val lifecycleOwner = context as LifecycleOwner // Cast en LifecycleOwner
    var detections by remember { mutableStateOf<List<Pair<RectF, String>>>(emptyList()) } // Liste des détections
    var previewSize by remember { mutableStateOf(android.util.Size(1, 1)) } // Taille de la prévisualisation

    Box(modifier = Modifier.fillMaxSize()) { // Boîte englobante plein écran

        CameraPreviewWithAnalyzer( // Affiche la caméra avec analyseur
            context = context, // Passe le contexte
            lifecycleOwner = lifecycleOwner, // Passe le lifecycleOwner
            onObjectsDetected = { boxes, size -> // Callback lors de détection
                detections = boxes // Met à jour les détections
                previewSize = size // Met à jour la taille de prévisualisation
            }
        )

        Canvas(modifier = Modifier.fillMaxSize()) { // Canvas pour dessiner les boîtes
            val canvasWidth = size.width // Largeur du canvas
            val canvasHeight = size.height // Hauteur du canvas

            val imageAspectRatio = previewSize.width.toFloat() / previewSize.height // Ratio image
            val canvasAspectRatio = canvasWidth / canvasHeight // Ratio canvas

            val scale: Float // Facteur d'échelle
            val offsetX: Float // Décalage X
            val offsetY: Float // Décalage Y

            if (canvasAspectRatio > imageAspectRatio) { // Si le canvas est plus large
                scale = canvasHeight / previewSize.height // Échelle selon la hauteur
                offsetX = (canvasWidth - previewSize.width * scale) / 2f // Centre horizontalement
                offsetY = 0f // Pas de décalage vertical
            } else { // Sinon
                scale = canvasWidth / previewSize.width // Échelle selon la largeur
                offsetX = 0f // Pas de décalage horizontal
                offsetY = (canvasHeight - previewSize.height * scale) / 2f // Centre verticalement
            }

            detections.forEachIndexed { index, (box, label) -> // Pour chaque détection
                val color = getRandomColorForLabel(label) // Récupère la couleur du label
                val scaledBox = RectF( // Calcule la boîte mise à l'échelle
                    box.left * scale + offsetX,
                    box.top * scale + offsetY,
                    box.right * scale + offsetX,
                    box.bottom * scale + offsetY
                )

                drawRect( // Dessine le rectangle de la boîte
                    color = color, // Couleur de la boîte
                    topLeft = Offset(scaledBox.left, scaledBox.top), // Coin supérieur gauche
                    size = androidx.compose.ui.geometry.Size(scaledBox.width(), scaledBox.height()), // Taille de la boîte
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f) // Style de trait
                )

                drawContext.canvas.nativeCanvas.drawText( // Dessine le texte du label
                    label, // Texte à dessiner
                    scaledBox.left, // Position X
                    scaledBox.top - 10, // Position Y (au-dessus de la boîte)
                    Paint().apply {
                        textSize = 36f // Taille du texte
                        val color = android.graphics.Color.WHITE // Couleur blanche
                        isAntiAlias = true // Lissage activé
                    }
                )
            }
        }

        IconButton( // Bouton retour
            onClick = { navController.popBackStack() }, // Action de retour
            modifier = Modifier.align(Alignment.TopStart).padding(16.dp) // Positionnement
        ) {
            Icon( // Icône de retour
                imageVector = Icons.AutoMirrored.Filled.ArrowBack, // Icône utilisée
                contentDescription = "Retour", // Description pour l'accessibilité
                tint = MaterialTheme.colorScheme.onSurface // Couleur de l'icône
            )
        }

        if (detections.isEmpty()) { // Si aucune détection
            Text( // Affiche un texte d'information
                text = "Aucune détection", // Texte affiché
                color = Color.White, // Couleur du texte
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp) // Positionnement
            )
        }
    }
}

@Composable
fun CameraPreviewWithAnalyzer( // Composable pour la prévisualisation caméra et l'analyse
    context: Context, // Contexte Android
    lifecycleOwner: LifecycleOwner, // Propriétaire du cycle de vie
    onObjectsDetected: (List<Pair<RectF, String>>, android.util.Size) -> Unit // Callback de détection
) {
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) } // Fournisseur de caméra
    val previewView = remember { PreviewView(context).apply { layoutParams = ViewGroup.LayoutParams(1080, 1920) } } // Vue de prévisualisation

    LaunchedEffect(Unit) { // Effet lancé au montage
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) { // Vérifie la permission caméra
            ActivityCompat.requestPermissions( // Demande la permission si nécessaire
                context as android.app.Activity,
                arrayOf(Manifest.permission.CAMERA),
                101
            )
            return@LaunchedEffect // Sort de l'effet si pas de permission
        }

        val labels = FileUtil.loadLabels(context, "labels.txt") // Charge les labels du modèle
        val model = SsdMobilenetV11Metadata1.newInstance(context) // Instancie le modèle ML
        val cameraProvider = cameraProviderFuture.get() // Récupère le fournisseur de caméra

        val preview = Preview.Builder().build().also { // Crée la prévisualisation
            it.setSurfaceProvider(previewView.surfaceProvider) // Définit le fournisseur de surface
        }

        val executor = Executors.newSingleThreadExecutor() // Exécuteur pour l'analyse
        val imageAnalysis = ImageAnalysis.Builder() // Analyseur d'image
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST) // Stratégie de backpressure
            .build()

        imageAnalysis.setAnalyzer(executor) { imageProxy -> // Définit l'analyseur d'image
            val mediaImage = imageProxy.image // Récupère l'image
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees // Récupère la rotation
            if (mediaImage != null) { // Si l'image existe
                val bitmap = rotateBitmap(toBitmap(mediaImage), rotationDegrees) // Convertit et fait pivoter l'image
                val resizedBitmap = Bitmap.createScaledBitmap(bitmap, 300, 300, true) // Redimensionne l'image
                val tensorImage = TensorImage.fromBitmap(resizedBitmap) // Crée un TensorImage
                val processedImage = ImageProcessor.Builder() // Prépare le prétraitement
                    .add(ResizeOp(300, 300, ResizeOp.ResizeMethod.BILINEAR)) // Ajoute le redimensionnement
                    .build()
                    .process(tensorImage) // Applique le prétraitement

                val outputs = model.process(processedImage) // Exécute le modèle
                val locations = outputs.locationsAsTensorBuffer.floatArray // Récupère les emplacements
                val classes = outputs.classesAsTensorBuffer.floatArray // Récupère les classes
                val scores = outputs.scoresAsTensorBuffer.floatArray // Récupère les scores

                val imageWidth = bitmap.width // Largeur de l'image
                val imageHeight = bitmap.height // Hauteur de l'image

                val allBoxes = mutableListOf<RectF>() // Liste des boîtes
                val allScores = mutableListOf<Float>() // Liste des scores
                val allLabels = mutableListOf<String>() // Liste des labels

                for (i in scores.indices) { // Parcourt tous les scores
                    val score = scores[i] // Score courant
                    if (score > 0.5f) { // Si le score est suffisant
                        val classIndex = classes[i].toInt() // Index de la classe
                        val label = labels.getOrNull(classIndex) ?: "Unknown" // Récupère le label

                        val top = locations[i * 4] * imageHeight // Coordonnée top
                        val left = locations[i * 4 + 1] * imageWidth // Coordonnée left
                        val bottom = locations[i * 4 + 2] * imageHeight // Coordonnée bottom
                        val right = locations[i * 4 + 3] * imageWidth // Coordonnée right

                        allBoxes.add(RectF(left, top, right, bottom)) // Ajoute la boîte
                        allScores.add(score) // Ajoute le score
                        allLabels.add("$label ${"%.0f%%".format(score * 100)}") // Ajoute le label formaté
                    }
                }

                val indices = nonMaxSuppression(allBoxes, allScores, 0.5f) // Applique la suppression non maximale
                val finalBoxes = indices.map { i -> allBoxes[i] to allLabels[i] } // Récupère les boîtes finales

                onObjectsDetected(finalBoxes, android.util.Size(imageWidth, imageHeight)) // Callback avec les résultats
            }
            imageProxy.close() // Ferme l'imageProxy
        }

        cameraProvider.unbindAll() // Détache toutes les utilisations précédentes
        cameraProvider.bindToLifecycle( // Lie la caméra au cycle de vie
            lifecycleOwner, // Propriétaire du cycle de vie
            CameraSelector.DEFAULT_BACK_CAMERA, // Caméra arrière
            preview, // Prévisualisation
            imageAnalysis // Analyseur d'image
        )
    }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize()) // Affiche la vue de prévisualisation
}

fun toBitmap(image: Image): Bitmap { // Convertit une Image en Bitmap
    val yBuffer = image.planes[0].buffer // Buffer Y
    val uBuffer = image.planes[1].buffer // Buffer U
    val vBuffer = image.planes[2].buffer // Buffer V

    val ySize = yBuffer.remaining() // Taille Y
    val uSize = uBuffer.remaining() // Taille U
    val vSize = vBuffer.remaining() // Taille V

    val nv21 = ByteArray(ySize + uSize + vSize) // Tableau pour NV21
    yBuffer.get(nv21, 0, ySize) // Copie Y
    vBuffer.get(nv21, ySize, vSize) // Copie V
    uBuffer.get(nv21, ySize + vSize, uSize) // Copie U

    val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null) // Crée une YuvImage
    val out = ByteArrayOutputStream() // Flux de sortie
    yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 100, out) // Compresse en JPEG
    val jpegBytes = out.toByteArray() // Récupère les bytes JPEG
    return BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size) // Décode en Bitmap
}

fun rotateBitmap(bitmap: Bitmap, rotationDegrees: Int): Bitmap { // Fait pivoter un Bitmap
    val matrix = Matrix() // Crée une matrice de transformation
    matrix.postRotate(rotationDegrees.toFloat()) // Applique la rotation
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true) // Retourne le bitmap pivoté
}
