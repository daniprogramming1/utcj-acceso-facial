package edu.utcj.acceso.ui.photo

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import edu.utcj.acceso.data.photo.PhotoCodec
import edu.utcj.acceso.ui.components.AlertBanner
import edu.utcj.acceso.ui.components.CameraPermissionGate
import edu.utcj.acceso.ui.components.GuidanceChip
import edu.utcj.acceso.ui.components.PrimaryButton
import edu.utcj.acceso.ui.components.SecondaryButton
import edu.utcj.acceso.ui.components.Tone
import edu.utcj.acceso.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Foto lista para guardar: la vista previa y el JPEG que se guardará. */
class CapturedPhoto(val preview: ImageBitmap, val jpeg: ByteArray)

private const val TAG = "PhotoCapture"
private val VIEWPORT_SHAPE = RoundedCornerShape(28.dp)
private val SHUTTER_SIZE = 76.dp

/**
 * Pantalla completa para que el GUARDIA tome la foto de credencial del alumno (cámara trasera).
 * La guía 3:4 marca lo que se guarda; la foto se recorta y comprime sola (~50 KB).
 * La imagen solo existe en memoria hasta que el guardia toca «Usar foto».
 */
@Composable
fun PhotoCaptureDialog(studentName: String, onUse: (CapturedPhoto) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val camera = remember { PhotoCameraState() }
        val scope = rememberCoroutineScope()
        var captured by remember { mutableStateOf<CapturedPhoto?>(null) }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        PhotoCaptureContent(
            studentName = studentName,
            review = captured?.preview,
            busy = busy,
            error = error,
            onShutter = {
                busy = true
                error = null
                camera.take(
                    onImage = { bitmap, rotation, view ->
                        scope.launch {
                            captured = runCatching {
                                withContext(Dispatchers.Default) {
                                    val photo = PhotoCodec.prepare(bitmap, rotation, view.width, view.height)
                                    CapturedPhoto(photo.asImageBitmap(), PhotoCodec.encode(photo))
                                }
                            }.onFailure { Log.w(TAG, "No se pudo procesar la foto", it) }.getOrNull()
                            if (captured == null) error = "No se pudo procesar la foto. Intenta de nuevo."
                            busy = false
                        }
                    },
                    onError = {
                        error = "La cámara no respondió. Intenta de nuevo."
                        busy = false
                    }
                )
            },
            onRetake = { captured = null },
            onUse = { captured?.let(onUse) },
            onCancel = onDismiss,
            camera = {
                CameraPermissionGate(onDark = true, reason = "La cámara se usa para tomar la foto de la credencial del alumno.") {
                    PhotoCameraView(camera)
                }
            }
        )
    }
}

/** Contenido sin cámara real (lo usan también las capturas de pantalla). */
@Composable
fun PhotoCaptureContent(
    studentName: String,
    review: ImageBitmap?,
    busy: Boolean,
    error: String?,
    onShutter: () -> Unit,
    onRetake: () -> Unit,
    onUse: () -> Unit,
    onCancel: () -> Unit,
    camera: @Composable () -> Unit
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(Spacing.lg)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Foto de la credencial", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    Text(studentName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cancelar foto")
                }
            }
            Spacer(Modifier.height(Spacing.md))
            Box(Modifier.fillMaxWidth().weight(1f).clip(VIEWPORT_SHAPE).background(Color.Black), contentAlignment = Alignment.Center) {
                if (review != null) {
                    Image(
                        review,
                        contentDescription = "Foto tomada de $studentName",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(Spacing.lg)
                    )
                } else {
                    camera()
                    FramingGuide()
                    GuidanceChip(
                        "Su cara dentro de la silueta, con luz de frente",
                        icon = Icons.Rounded.Face,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(Spacing.lg)
                    )
                }
            }
            Spacer(Modifier.height(Spacing.md))
            error?.let {
                AlertBanner(title = "Sin foto", message = it, tone = Tone.Danger, icon = Icons.Rounded.CameraAlt)
                Spacer(Modifier.height(Spacing.md))
            }
            if (review != null) {
                Text(
                    "¿Se ve bien su cara? Sin gorra ni lentes oscuros. El alumno no podrá cambiarla.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(Spacing.md))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    SecondaryButton("Repetir", onRetake, Modifier.weight(1f), icon = Icons.Rounded.Refresh)
                    PrimaryButton("Usar foto", onUse, Modifier.weight(1f), icon = Icons.Rounded.Check)
                }
            } else {
                Shutter(busy, onShutter, Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

/** Botón de disparo grande, con giro mientras se procesa la foto. */
@Composable
private fun Shutter(busy: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val ring = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .size(SHUTTER_SIZE)
            .border(4.dp, ring, CircleShape)
            .padding(8.dp)
            .clip(CircleShape)
            .background(ring)
            .clickable(enabled = !busy, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (busy) "Procesando foto" else "Tomar foto" },
        contentAlignment = Alignment.Center
    ) {
        if (busy) CircularProgressIndicator(color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 3.dp, modifier = Modifier.size(28.dp))
        else Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
    }
}

/**
 * Guía tipo credencial: oscurece fuera del recuadro 3:4 (lo que se guarda) y marca una silueta
 * para la cara. Usa [PhotoCodec.GUIDE_WIDTH_FRACTION], la misma proporción que el recorte.
 */
@Composable
private fun FramingGuide() {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width * PhotoCodec.GUIDE_WIDTH_FRACTION
        val h = w * PhotoCodec.HEIGHT / PhotoCodec.WIDTH
        val tl = Offset((size.width - w) / 2f, (size.height - h) / 2f)
        val r = CornerRadius(w * 0.06f)
        val hole = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            addRoundRect(RoundRect(tl.x, tl.y, tl.x + w, tl.y + h, r))
        }
        drawPath(hole, Color.Black.copy(alpha = 0.55f))
        drawRoundRect(Color.White, tl, Size(w, h), r, style = Stroke(3.dp.toPx()))
        // Silueta: óvalo de la cara en el tercio superior, como en una credencial.
        val faceW = w * 0.56f
        val faceH = faceW * 1.3f
        drawOval(
            Color.White.copy(alpha = 0.75f),
            topLeft = Offset(tl.x + (w - faceW) / 2f, tl.y + h * 0.14f),
            size = Size(faceW, faceH),
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        )
    }
}

/** Puente entre Compose y CameraX: la captura y el tamaño del visor (para recortar igual). */
private class PhotoCameraState {
    var capture: ImageCapture? = null
    var viewSize: IntSize = IntSize.Zero
    var context: Context? = null

    fun take(onImage: (Bitmap, Int, IntSize) -> Unit, onError: () -> Unit) {
        val c = capture
        val ctx = context
        if (c == null || ctx == null || viewSize == IntSize.Zero) return onError()
        c.takePicture(ContextCompat.getMainExecutor(ctx), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val rotation = image.imageInfo.rotationDegrees
                val bitmap = try { image.toBitmap() } finally { image.close() }
                onImage(bitmap, rotation, viewSize)
            }

            override fun onError(exception: ImageCaptureException) {
                Log.w(TAG, "Fallo al tomar la foto", exception)
                onError()
            }
        })
    }
}

@Composable
private fun PhotoCameraView(state: PhotoCameraState) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    // Vista previa y foto con la misma proporción 4:3: lo que se ve es lo que se recorta.
    val selector = remember {
        ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY).build()
    }
    val preview = remember { Preview.Builder().setResolutionSelector(selector).build() }
    val capture = remember {
        ImageCapture.Builder()
            .setResolutionSelector(selector)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    DisposableEffect(Unit) {
        state.capture = capture
        state.context = context
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            }.onFailure { Log.w(TAG, "No se pudo abrir la cámara trasera", it) }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            state.capture = null
            // Libera la cámara para que el escáner de QR la vuelva a tomar.
            runCatching { future.get().unbind(preview, capture) }
        }
    }
    AndroidView(
        modifier = Modifier.fillMaxSize().onSizeChanged { state.viewSize = it },
        factory = { ctx ->
            PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                scaleType = PreviewView.ScaleType.FILL_CENTER
                preview.setSurfaceProvider(surfaceProvider)
            }
        }
    )
}

/** Foto de credencial a 3:4; sin foto, dibuja [placeholder] (las iniciales). */
@Composable
fun CredentialPhoto(photo: ImageBitmap?, name: String, modifier: Modifier = Modifier, placeholder: @Composable (Modifier) -> Unit) {
    if (photo == null) {
        placeholder(modifier)
    } else {
        Image(
            photo,
            contentDescription = "Foto de $name",
            contentScale = ContentScale.Crop,
            modifier = modifier.aspectRatio(PhotoCodec.WIDTH.toFloat() / PhotoCodec.HEIGHT).clip(MaterialTheme.shapes.medium)
        )
    }
}
