package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.mobile.compose.colorFabActive
import com.v2ray.ang.ui.mobile.compose.colorFabInactiveDark
import com.v2ray.ang.ui.mobile.compose.colorFabInactiveLight
import com.v2ray.ang.ui.mobile.main.MainAction
import kotlin.math.roundToInt

private val KNOB_SIZE = 56.dp
private val BAR_MAX_WIDTH = 480.dp
private const val TEXT_MAX_SP = 14f
private const val TEXT_MIN_SP = 10f
private const val TEXT_LINE_HEIGHT_FACTOR = 1.3f

/** Swipe the thumb right to connect and left to disconnect. Tap the status text to test ping. */
@Composable
fun MainBottomBar(
    displayText: String,
    isRunning: Boolean,
    isDarkTheme: Boolean,
    onAction: (MainAction) -> Unit,
    modifier: Modifier = Modifier,
    onPingTargetClick: () -> Unit = {},
    onConnectTargetClick: () -> Unit = {}
) {
    val textDirection = LocalLayoutDirection.current
    var dragging by remember { mutableStateOf(false) }
    var dragX by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val twoLinesHeight = with(density) { (TEXT_MAX_SP * TEXT_LINE_HEIGHT_FACTOR * 2).sp.toDp() }
    val trackHeight = maxOf(KNOB_SIZE + 4.dp, twoLinesHeight + 20.dp)
    val knobInset = (trackHeight - KNOB_SIZE) / 2
    LaunchedEffect(isRunning) { dragging = false; dragX = 0f }

    Box(
        modifier = modifier.widthIn(max = BAR_MAX_WIDTH).fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth().height(trackHeight)) {
                val maxOffset = with(density) { (maxWidth - KNOB_SIZE).toPx() }
                val animatedX by animateFloatAsState(
                    targetValue = if (isRunning) maxOffset else 0f,
                    animationSpec = tween(320),
                    label = "connectionThumbPosition"
                )
                Box(Modifier.matchParentSize().shadow(3.dp, CircleShape)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh))

                CompositionLocalProvider(LocalLayoutDirection provides textDirection) {
                    Box(
                        Modifier.align(Alignment.Center).fillMaxWidth()
                            .absolutePadding(left = KNOB_SIZE + knobInset + 10.dp, right = KNOB_SIZE + knobInset + 10.dp)
                            .clickable { onAction(MainAction.TestCurrentServer); onPingTargetClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        var fontSize by remember(displayText) { mutableFloatStateOf(TEXT_MAX_SP) }
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = fontSize.sp,
                                lineHeight = (fontSize * TEXT_LINE_HEIGHT_FACTOR).sp,
                                lineHeightStyle = LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.None
                                )
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { if (it.hasVisualOverflow && fontSize > TEXT_MIN_SP) fontSize = (fontSize - 1f).coerceAtLeast(TEXT_MIN_SP) },
                            modifier = Modifier.semantics { contentDescription = displayText }
                        )
                    }
                }

                val thumbX = if (dragging) dragX else animatedX
                Box(
                    Modifier.offset { IntOffset(thumbX.roundToInt(), 0) }
                        .padding(top = knobInset).size(KNOB_SIZE)
                        .shadow(6.dp, CircleShape).clip(CircleShape)
                        .background(if (isRunning) colorFabActive else if (isDarkTheme) colorFabInactiveDark else colorFabInactiveLight)
                        .pointerInput(isRunning, maxOffset) {
                            detectDragGestures(
                                onDragStart = { dragging = true; dragX = if (isRunning) maxOffset else 0f },
                                onDragCancel = { dragging = false; dragX = 0f },
                                onDragEnd = {
                                    val threshold = maxOffset * 0.30f
                                    val toggle = if (isRunning) dragX <= maxOffset - threshold else dragX >= threshold
                                    dragging = false
                                    dragX = 0f
                                    if (toggle) { onAction(MainAction.ToggleService); onConnectTargetClick() }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragX = (dragX + amount.x).coerceIn(0f, maxOffset)
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = if (isRunning) painterResource(R.drawable.ic_stop_24dp) else painterResource(R.drawable.ic_play_24dp),
                        contentDescription = stringResource(if (isRunning) R.string.acc_stop else R.string.acc_start),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp).graphicsLayer { scaleX = 1.08f; scaleY = 1.08f }
                    )
                }
            }
        }
    }
}
