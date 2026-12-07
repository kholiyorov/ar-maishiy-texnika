package uz.ar.maishiytexnika.ui

import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.getUpdatedPlanes
import io.github.sceneview.ar.placementHit
import io.github.sceneview.capture.rememberSceneRecorder
import io.github.sceneview.gesture.NodeEditingOverlay
import io.github.sceneview.gesture.rememberNodeEditingFeedback
import io.github.sceneview.math.Scale
import io.github.sceneview.rememberARView
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberModelInstance
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberOnGestureListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.ar.maishiytexnika.data.Appliance
import uz.ar.maishiytexnika.data.Catalog
import uz.ar.maishiytexnika.util.GallerySaver
import io.github.sceneview.node.ModelNode as ModelNodeImpl
import io.github.sceneview.node.Node as NodeImpl

/** Sahnaga joylashtirilgan bitta virtual buyum. */
private data class PlacedItem(
    val id: Long,
    val anchor: Anchor,
    val applianceId: String,
)

/** Oxirgi ARCore kadrini saqlash uchun oddiy konteyner (Compose holatini har kadrda o'zgartirmaslik uchun). */
private class FrameHolder {
    var frame: Frame? = null
}

private const val NODE_PREFIX = "item:"
private const val MIN_SCALE = 0.3f
private const val MAX_SCALE = 3f

/**
 * AR-kamera ekrani.
 *
 * Imkoniyatlar:
 *  - kamera tasvirini ko'rsatish va gorizontal sirtlarni (pol, stol) aniqlash;
 *  - pastki katalogdan modelni tanlab, aniqlangan sirtga bosib joylashtirish;
 *  - bir vaqtning o'zida bir nechta obyekt;
 *  - obyektni tanlash (ustiga bosish), barmoq bilan ko'chirish, ikki barmoq bilan
 *    aylantirish va kattalashtirish/kichraytirish, shuningdek tugmalar orqali boshqarish;
 *  - tanlangan obyektni o'chirish, boshqa modelga almashtirish, hammasini tozalash;
 *  - sahna skrinshotini galereyaga saqlash.
 */
@Composable
fun ArScreen(
    catalog: List<Appliance>,
    initialApplianceId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val engine = rememberEngine()
    val modelLoader = rememberModelLoader(engine)
    val view = rememberARView(engine)
    val recorder = rememberSceneRecorder()

    val byId = remember(catalog) { catalog.associateBy { it.id } }
    var currentId by remember { mutableStateOf(initialApplianceId) }
    val items = remember { mutableStateListOf<PlacedItem>() }
    val nodes = remember { mutableStateMapOf<Long, ModelNodeImpl>() }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var nextId by remember { mutableLongStateOf(1L) }
    val frameHolder = remember { FrameHolder() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var planeFound by remember { mutableStateOf(false) }
    var trackingFailure by remember { mutableStateOf<TrackingFailureReason?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf(false) }

    // Qisqa xabarni 2,5 soniyadan keyin yashirish
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2500)
            toast = null
        }
    }

    fun placeAt(x: Float, y: Float) {
        val frame = frameHolder.frame ?: return
        // Faqat aniqlangan tekislik (plane) ichiga tushgan nuqtalarni qabul qilamiz
        val hit = placementHit(frame, x, y, instantPlacement = false)
        if (hit == null) {
            toast = if (planeFound) "Pol yoki stol ustiga bosing" else "Avval sirt aniqlanishini kuting"
            return
        }
        val anchor = hit.createAnchorOrNull() ?: return
        val id = nextId++
        items += PlacedItem(id, anchor, currentId)
        selectedId = id
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun removeItem(id: Long) {
        val index = items.indexOfFirst { it.id == id }
        if (index >= 0) {
            runCatching { items[index].anchor.detach() }
            items.removeAt(index)
        }
        nodes.remove(id)
        if (selectedId == id) selectedId = items.lastOrNull()?.id
    }

    fun clearAll() {
        items.forEach { runCatching { it.anchor.detach() } }
        items.clear()
        nodes.clear()
        selectedId = null
    }

    fun replaceSelected() {
        val id = selectedId ?: return
        val index = items.indexOfFirst { it.id == id }
        if (index < 0 || items[index].applianceId == currentId) return
        nodes.remove(id)
        items[index] = items[index].copy(applianceId = currentId)
        toast = "Almashtirildi: ${byId[currentId]?.name}"
    }

    fun rotateSelected(degrees: Float) {
        val node = selectedId?.let { nodes[it] } ?: return
        node.quaternion = node.quaternion * Quaternion.fromAxisAngle(Float3(0f, 1f, 0f), degrees)
    }

    fun scaleSelected(factor: Float) {
        val node = selectedId?.let { nodes[it] } ?: return
        val s = (node.scale.x * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        node.scale = Scale(s)
    }

    fun resetSelectedScale() {
        val node = selectedId?.let { nodes[it] } ?: return
        node.scale = Scale(1f)
        toast = "Haqiqiy o'lcham (1:1)"
    }

    fun takeScreenshot() {
        scope.launch {
            val bitmap = recorder.takePhoto()
            if (bitmap == null) {
                toast = "Skrinshot olinmadi, qayta urinib ko'ring"
                return@launch
            }
            flash = true
            val where = GallerySaver.save(context, bitmap)
            flash = false
            if (where != null) {
                Toast.makeText(context, "Saqlandi: $where", Toast.LENGTH_LONG).show()
            } else {
                toast = "Saqlashda xatolik"
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        ARSceneView(
            modifier = Modifier.fillMaxSize(),
            engine = engine,
            modelLoader = modelLoader,
            view = view,
            planeRenderer = true,
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL,
            surfaceMirrorer = recorder.surfaceMirrorer,
            onSessionUpdated = { _, frame ->
                frameHolder.frame = frame
                if (!planeFound) {
                    val found = frame.getUpdatedPlanes().any {
                        it.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                            it.trackingState == TrackingState.TRACKING
                    }
                    if (found) planeFound = true
                }
            },
            onTrackingFailureChanged = { reason ->
                trackingFailure = reason?.takeIf { it != TrackingFailureReason.NONE }
            },
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { event, node ->
                    val tappedItem = itemIdOf(node)
                    if (tappedItem != null) {
                        // Mavjud obyektga bosildi — uni tanlaymiz
                        selectedId = tappedItem
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else {
                        placeAt(event.x, event.y)
                    }
                },
            ),
        ) {
            items.forEach { item ->
                key(item.id) {
                    AnchorNode(anchor = item.anchor) {
                        key(item.applianceId) {
                            val path = byId[item.applianceId]?.modelPath ?: "models/${item.applianceId}.glb"
                            val instance = rememberModelInstance(modelLoader, path)
                            if (instance != null) {
                                ModelNode(
                                    modelInstance = instance,
                                    // Modellar haqiqiy o'lchamda (metr) yaratilgan — scaleToUnits ishlatilmaydi
                                    isEditable = true,
                                    apply = {
                                        name = NODE_PREFIX + item.id
                                        isPositionEditable = true
                                        isRotationEditable = true
                                        isScaleEditable = true
                                        editableScaleRange = MIN_SCALE..MAX_SCALE
                                        scaleGestureSensitivity = 0.5f
                                        isShadowCaster = true
                                        // Tugunni boshqaruv tugmalari uchun eslab qolamiz
                                        // (kompozitsiyadan tashqarida, asosiy oqimda yoziladi)
                                        val created = this
                                        mainHandler.post {
                                            if (items.any { it.id == item.id }) nodes[item.id] = created
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Tanlangan obyekt atrofidagi halqa va gesture ko'rsatkichlari
        val selectedNode = selectedId?.let { nodes[it] }
        if (selectedNode != null) {
            key(selectedNode) {
                NodeEditingOverlay(
                    state = rememberNodeEditingFeedback(selectedNode),
                    view = view,
                    modifier = Modifier.fillMaxSize(),
                    selected = true,
                )
            }
        }

        if (flash) {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.5f)))
        }

        // ---------------------------------------------------------- yuqori panel
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton("←", "Orqaga", onClick = onBack)
                Spacer(Modifier.width(10.dp))
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        "Joylashtirilgan: ${items.size} ta",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                RoundButton("🗑", "Hammasini tozalash", enabled = items.isNotEmpty(), onClick = { clearAll() })
                Spacer(Modifier.width(8.dp))
                RoundButton("📷", "Skrinshot", background = Accent, contentColor = Color.Black, onClick = { takeScreenshot() })
            }

            Spacer(Modifier.height(10.dp))
            val hint = when {
                trackingFailure != null -> trackingMessage(trackingFailure)
                !planeFound -> "Telefonni polga qaratib, sekin u yoq-bu yoqqa harakatlantiring…"
                items.isEmpty() -> "Sirt topildi! Nuqtali joyga bosib, buyumni joylashtiring"
                else -> null
            }
            AnimatedVisibility(visible = hint != null || toast != null, enter = fadeIn(), exit = fadeOut()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        toast ?: hint.orEmpty(),
                        color = Color.White,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        // ---------------------------------------------------------- pastki panel
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            val selectedItem = items.firstOrNull { it.id == selectedId }
            if (selectedItem != null) {
                SelectedPanel(
                    appliance = byId[selectedItem.applianceId],
                    canReplace = selectedItem.applianceId != currentId,
                    replaceName = byId[currentId]?.name.orEmpty(),
                    onRotateLeft = { rotateSelected(15f) },
                    onRotateRight = { rotateSelected(-15f) },
                    onScaleDown = { scaleSelected(1f / 1.1f) },
                    onScaleUp = { scaleSelected(1.1f) },
                    onResetScale = { resetSelectedScale() },
                    onReplace = { replaceSelected() },
                    onDelete = { removeItem(selectedItem.id) },
                    onDeselect = { selectedId = null },
                )
            }
            ModelPicker(catalog = catalog, currentId = currentId, onPick = { currentId = it })
        }
    }
}

/** Bosilgan sahna tuguni (yoki uning ota-tugunlaridan birini) joylashtirilgan buyum ID siga aylantiradi. */
private fun itemIdOf(node: NodeImpl?): Long? {
    var n = node
    while (n != null) {
        val name = n.name
        if (name != null && name.startsWith(NODE_PREFIX)) {
            return name.removePrefix(NODE_PREFIX).toLongOrNull()
        }
        n = n.parent
    }
    return null
}

private fun trackingMessage(reason: TrackingFailureReason?): String = when (reason) {
    TrackingFailureReason.INSUFFICIENT_LIGHT -> "Xona juda qorong'i — yorug'likni yoqing"
    TrackingFailureReason.EXCESSIVE_MOTION -> "Telefonni sekinroq harakatlantiring"
    TrackingFailureReason.INSUFFICIENT_FEATURES -> "Naqshli yoki teksturali sirtga qarating"
    TrackingFailureReason.CAMERA_UNAVAILABLE -> "Kamera band — boshqa ilovalarni yoping"
    TrackingFailureReason.BAD_STATE -> "AR qayta ishga tushirilmoqda…"
    else -> "Kuzatuv yo'qoldi — telefonni sekin harakatlantiring"
}

@Composable
private fun RoundButton(
    symbol: String,
    description: String,
    enabled: Boolean = true,
    background: Color = Color.Black.copy(alpha = 0.55f),
    contentColor: Color = Color.White,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (enabled) background else background.copy(alpha = 0.25f),
        contentColor = contentColor,
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClickLabel = description, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 20.sp, color = if (enabled) contentColor else contentColor.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun ControlChip(label: String, modifier: Modifier = Modifier, danger: Boolean = false, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (danger) Color(0xFFD32F2F) else Color.White.copy(alpha = 0.15f),
        contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            label,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 9.dp),
        )
    }
}

@Composable
private fun SelectedPanel(
    appliance: Appliance?,
    canReplace: Boolean,
    replaceName: String,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onScaleDown: () -> Unit,
    onScaleUp: () -> Unit,
    onResetScale: () -> Unit,
    onReplace: () -> Unit,
    onDelete: () -> Unit,
    onDeselect: () -> Unit,
) {
    Surface(
        color = Color(0xE6101828),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        appliance?.name ?: "Tanlangan obyekt",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                    Text(
                        (appliance?.sizeLabel ?: "") + " · surish, aylantirish, chimdash",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                    )
                }
                Text(
                    "✕",
                    color = Color.White,
                    fontSize = 18.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onDeselect)
                        .padding(8.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlChip("⟲ 15°", Modifier.weight(1f), onClick = onRotateLeft)
                ControlChip("⟳ 15°", Modifier.weight(1f), onClick = onRotateRight)
                ControlChip("－", Modifier.weight(1f), onClick = onScaleDown)
                ControlChip("＋", Modifier.weight(1f), onClick = onScaleUp)
                ControlChip("1:1", Modifier.weight(1f), onClick = onResetScale)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canReplace) {
                    ControlChip("⇄ $replaceName", Modifier.weight(1.6f), onClick = onReplace)
                }
                ControlChip("O'chirish", Modifier.weight(1f), danger = true, onClick = onDelete)
            }
        }
    }
}

@Composable
private fun ModelPicker(catalog: List<Appliance>, currentId: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        val index = catalog.indexOfFirst { it.id == currentId }
        if (index > 0) listState.scrollToItem(index)
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(top = 8.dp, bottom = 10.dp)
    ) {
        Text(
            "Joylashtirish uchun model: ${catalog.firstOrNull { it.id == currentId }?.name.orEmpty()}",
            color = Color.White,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(catalog, key = { it.id }) { item ->
                val selected = item.id == currentId
                val bitmap = remember(item.id) { Catalog.thumbnail(context, item)?.asImageBitmap() }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(76.dp)
                        .clickable { onPick(item.id) },
                ) {
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(
                                width = if (selected) 3.dp else 0.dp,
                                color = if (selected) Accent else Color.Transparent,
                                shape = RoundedCornerShape(14.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(62.dp),
                            )
                        }
                    }
                    Text(
                        item.name,
                        color = if (selected) Accent else Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
