package me.neko.nzhelper.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.neko.nzhelper.ui.theme.LocalDarkMode
import me.neko.nzhelper.ui.theme.LocalThemeState
import me.neko.nzhelper.ui.theme.glassBackdrop
import me.neko.nzhelper.ui.theme.liquidGlassBorderColor
import me.neko.nzhelper.ui.theme.liquidGlassContainerColor
import me.neko.nzhelper.ui.theme.liquidGlassHighlightColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun floatingBarContentBottomInset(): Dp =
    if (LocalThemeState.current.floatingBottomBar) floatingBarBottomOverlayHeight() else 0.dp

@Composable
fun floatingBarBottomOverlayHeight(): Dp = with(LocalDensity.current) {
    WindowInsets.navigationBars.getBottom(this).toDp() + 84.dp
}

@Composable
fun RecordNavigationBar(
    pagerState: PagerState,
    onItemClick: (Int) -> Unit,
    floating: Boolean,
    modifier: Modifier = Modifier
) {
    val tint = liquidGlassContainerColor()
    val shape = RoundedCornerShape(28.dp)
    val palette = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThreshold = with(density) { 56.dp.toPx() }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    var startPage by remember { mutableIntStateOf(0) }
    val pageCount = BottomNavItem.items.size

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (floating) {
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                } else {
                    Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                }
            )
            .height(64.dp)
            .clip(shape)
            .glassBackdrop(tint, radius = 24.dp)
            .border(1.dp, liquidGlassBorderColor(), shape)
            .pointerInput(pagerState, pageCount) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragAccum = 0f
                        startPage = pagerState.currentPage
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragAccum += dragAmount
                        // 让 pager 实时跟随手指滚动，胶囊随 currentPageOffsetFraction 移动
                        scope.launch { pagerState.scroll { scrollBy(-dragAmount) } }
                    },
                    onDragEnd = {
                        val target = when {
                            dragAccum <= -swipeThreshold && startPage < pageCount - 1 -> startPage + 1
                            dragAccum >= swipeThreshold && startPage > 0 -> startPage - 1
                            else -> startPage
                        }
                        scope.launch { pagerState.animateScrollToPage(target) }
                        dragAccum = 0f
                    },
                    onDragCancel = {
                        dragAccum = 0f
                        scope.launch { pagerState.animateScrollToPage(startPage) }
                    }
                )
            }
    ) {
        BoxWithConstraints(Modifier.matchParentSize()) {
            val itemWidth = maxWidth / pageCount
            val offsetFraction by remember { derivedStateOf { pagerState.currentPageOffsetFraction } }
            val currentPage = pagerState.currentPage
            val capsuleMargin = 5.dp
            val capsuleWidth = itemWidth - capsuleMargin * 2
            val capsuleX = itemWidth * (currentPage + offsetFraction) + capsuleMargin

            Box(Modifier.matchParentSize()) {
                // 浮动胶囊（底层）：跟随手指横向滑动，高斯模糊毛玻璃 + 大圆角
                LiquidGlassCapsule(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = capsuleX)
                        .width(capsuleWidth)
                )
                // item 行（上层）：仅图标 + 文字，透明背景
                Row(Modifier.matchParentSize()) {
                    BottomNavItem.items.forEachIndexed { index, item ->
                        LiquidNavItem(
                            selected = currentPage == index,
                            onClick = { onItemClick(index) },
                            icon = item.icon,
                            label = item.title,
                            selectedColor = palette.primary,
                            unselectedColor = palette.onSurfaceVariantSummary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 底部导航的选中胶囊：多层液态玻璃。
 *
 * 第 1 层用 [glassBackdrop]（hazeBlur 高斯模糊）透出底栏后的内容形成毛玻璃底，
 * 再叠加主色半透明底、顶部高光渐变与细描边，圆角较大，形成圆润的液态玻璃胶囊。
 */
@Composable
private fun LiquidGlassCapsule(modifier: Modifier) {
    val dark = LocalDarkMode.current
    val palette = MiuixTheme.colorScheme
    val capsuleShape = RoundedCornerShape(26.dp)
    val baseColor = palette.primary.copy(alpha = if (dark) 0.22f else 0.16f)

    Box(
        modifier = modifier
            .height(52.dp)
            .clip(capsuleShape)
            .glassBackdrop(liquidGlassContainerColor(), radius = 32.dp)
            .background(baseColor)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        liquidGlassHighlightColor().copy(alpha = if (dark) 0.16f else 0.5f),
                        Color.Transparent,
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = 200f
                )
            )
            .border(1.dp, liquidGlassBorderColor(), capsuleShape)
    )
}

/**
 * 底部导航项：仅图标（上）+ 文字（下），背景透明，选中态由后方的浮动胶囊承担。
 */
@Composable
private fun LiquidNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selectedColor: Color,
    unselectedColor: Color,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val contentColor by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "liquidNavContent"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.92f
            selected -> 1.08f
            else -> 1f
        },
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "liquidNavScale"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier
                .size(22.dp)
                .scale(scale)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = contentColor
        )
    }
}
