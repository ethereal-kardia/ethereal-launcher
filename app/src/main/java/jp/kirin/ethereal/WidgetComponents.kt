package jp.kirin.ethereal

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.roundToInt
/**
 * ウィジェット編集モードのリサイズハンドル。
 * dirH: -1=左辺, 1=右辺, 0=無し / dirV: -1=上辺, 1=下辺, 0=無し。
 */
@Composable
internal fun BoxScope.WidgetResizeHandle(
    id: Int,
    dirH: Int,
    dirV: Int,
    alignment: Alignment,
    w: Dp,
    h: Dp,
    unitWpx: Float,
    unitHpx: Float,
    step: Int,
    perPageUnits: Int,
    perVPageUnits: Int = 0,
    latestColumns: IntArray,
    latestRects: Map<Int, WidgetGrid>,
    iconBlocked: (WidgetGrid) -> Boolean,
    dragRects: MutableMap<Int, WidgetGrid>,
    haptic: HapticFeedback,
    onConflict: (Boolean, Int?) -> Unit,
    onStart: () -> Unit,
    onEnd: () -> Unit,
    onCommit: (WidgetGrid?, WidgetGrid) -> Unit
) {
    val latestIconBlocked by rememberUpdatedState(iconBlocked)
    val latestOnConflict by rememberUpdatedState(onConflict)
    val latestOnStart by rememberUpdatedState(onStart)
    val latestOnEnd by rememberUpdatedState(onEnd)
    val latestOnCommit by rememberUpdatedState(onCommit)
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        Modifier.align(alignment).size(w, h)
            .onGloballyPositioned { handleCoords = it }
            .background(Color(0xFF7FE3EE).copy(alpha = 0.9f), RoundedCornerShape(50))
            .semantics {
                val hLabel = when { dirH < 0 -> "左"; dirH > 0 -> "右"; else -> "中" }
                val vLabel = when { dirV < 0 -> "上"; dirV > 0 -> "下"; else -> "中" }
                contentDescription = "サイズ変更($hLabel$vLabel)"
            }
            .pointerInput(id, dirH, dirV, unitWpx, unitHpx, step, perPageUnits, perVPageUnits) {
                var lastStepKey = ""
                var start: WidgetGrid? = null
                var startRoot: Offset? = null
                var accX = 0f
                var accY = 0f
                detectDragGestures(
                    onDragStart = { startOffset ->
                        start = dragRects[id] ?: latestRects[id]
                        startRoot = handleCoords?.takeIf { it.isAttached }?.localToRoot(startOffset)
                        accX = 0f
                        accY = 0f
                        latestOnStart()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDrag = { change, drag ->
                        val st = start ?: return@detectDragGestures
                        if (unitWpx <= 0f || unitHpx <= 0f) return@detectDragGestures
                        change.consume()
                        val sr = startRoot
                        val curRoot = handleCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                        if (sr != null && curRoot != null) {
                            accX = curRoot.x - sr.x
                            accY = curRoot.y - sr.y
                        } else {
                            accX += drag.x
                            accY += drag.y
                        }
                        val cols = latestColumns[0]
                        val pageUnits = perPageUnits.coerceAtLeast(1)
                        val pageStart = (st.col / pageUnits) * pageUnits
                        val pageEnd = minOf(cols, pageStart + pageUnits)
                        val dX = (accX / unitWpx / step).roundToInt() * step
                        val dY = (accY / unitHpx / step).roundToInt() * step
                        var c = st.col
                        var sx = st.spanX
                        var r = st.row
                        var sy = st.spanY
                        if (dirH > 0) {
                            sx = (st.spanX + dX).coerceIn(1, (pageEnd - st.col).coerceAtLeast(1))
                        } else if (dirH < 0) {
                            val nc = (st.col + dX).coerceIn(pageStart, st.col + st.spanX - 1)
                            c = nc
                            sx = st.col + st.spanX - nc
                        }
                        val vPageStart = if (perVPageUnits > 0) (st.row / perVPageUnits) * perVPageUnits else 0
                        val vPageEnd = if (perVPageUnits > 0) vPageStart + perVPageUnits else SettingsStore.MAX_ROWS * GRID_SUB
                        if (dirV > 0) {
                            sy = (st.spanY + dY).coerceIn(1, (vPageEnd - st.row).coerceAtLeast(1))
                        } else if (dirV < 0) {
                            val nr = (st.row + dY).coerceIn(vPageStart, st.row + st.spanY - 1)
                            r = nr
                            sy = st.row + st.spanY - nr
                        }
                        val wanted = WidgetGrid(c, r, sx, sy)
                        // 重なったら隣接ウィジェットの端まで詰める（半セル刻みでも隙間を残さない）
                        val cand = if (findConflictPartner(wanted, id, latestRects) != null) {
                            clampResizeToNeighbors(
                                st, wanted, dirH, dirV,
                                latestRects.filterKeys { it != id }.values.toList(),
                                pageEnd, vPageEnd
                            )
                        } else wanted
                        val partner = findConflictPartner(cand, id, latestRects)
                        val conflict = partner != null || latestIconBlocked(cand)
                        if (conflict) {
                            latestOnConflict(true, partner)
                        } else {
                            latestOnConflict(false, null)
                            dragRects[id] = cand
                            // 1マス拡縮するたびに軽い触覚フィードバック
                            val stepKey = "${cand.col},${cand.row},${cand.spanX},${cand.spanY}"
                            if (stepKey != lastStepKey) {
                                lastStepKey = stepKey
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onDragEnd = {
                        latestOnConflict(false, null)
                        latestOnEnd()
                        val st = start
                        start = null
                        startRoot = null
                        val cur = dragRects[id]
                        if (cur != null && cur != st) latestOnCommit(st, cur)
                    },
                    onDragCancel = {
                        latestOnConflict(false, null)
                        latestOnEnd()
                        start?.let { dragRects[id] = it }
                        start = null
                        startRoot = null
                    }
                )
            }
    )
}

/**
 * AppWidgetHostView を包み、ウィジェット本体がタッチを消費しても長押しを検知する Android 側ラッパー。
 * 長押し確定時は子へ ACTION_CANCEL を送ってウィジェット側の長押し処理を止め、以降のイベントを消費する。
 */
internal class WidgetTouchShield(context: Context) : FrameLayout(context) {
    var onLongPress: (() -> Unit)? = null
    // 指が乗っているか（DOWN〜UP/CANCEL）を親へ通知
    var onTouchActive: ((Boolean) -> Unit)? = null
    // 編集中か（true の間は子ウィジェットへタッチを渡さない）
    var editingActive: (() -> Boolean)? = null
    // 編集中にタップされた → 選択をこのウィジェットに切り替える
    var onTapInEditing: (() -> Unit)? = null
    // 横ページスライドが有効か・ドラッグ増分(次ページ方向が正)・終了時速度(次ページ方向が正)
    var canHorizontalDrag: (() -> Boolean)? = null
    var onHorizontalDrag: ((Float) -> Unit)? = null
    var onHorizontalDragEnd: ((Float) -> Unit)? = null

    private val handler = Handler(Looper.getMainLooper())
    private val timeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastRawX = 0f
    private var velocityTracker: VelocityTracker? = null
    private var armed = false
    private var fired = false
    private var suppressed = false
    private var suppressedMoved = false
    // 0=未確定, 1=親へ委譲(非スクロール縦スワイプ), 2=子ウィジェット内スクロール優先, 3=横ページスライド直接駆動
    private var gestureMode = 0
    private val exclusionRect = android.graphics.Rect()
    private val exclusionList = listOf(exclusionRect)

    private fun trackRawMovement(ev: MotionEvent) {
        val rawEv = MotionEvent.obtain(ev.downTime, ev.eventTime, ev.action, ev.rawX, ev.rawY, ev.metaState)
        velocityTracker?.addMovement(rawEv)
        rawEv.recycle()
    }

    private fun recycleVelocityTracker() {
        velocityTracker?.recycle()
        velocityTracker = null
    }

    private fun canAnyChildScrollVertically(v: View, dir: Int): Boolean {
        if (v !== this && v.canScrollVertically(dir)) return true
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                if (canAnyChildScrollVertically(v.getChildAt(i), dir)) return true
            }
        }
        return false
    }

    private fun hasVerticalScrollableChild(v: View): Boolean {
        if (v !== this && (v.canScrollVertically(1) || v.canScrollVertically(-1) || v is android.widget.AbsListView || v is android.widget.ScrollView)) {
            return true
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                if (hasVerticalScrollableChild(v.getChildAt(i))) return true
            }
        }
        return false
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val w = right - left
            val h = bottom - top
            if (w > 0 && h > 0) {
                val headerH = (56f * resources.displayMetrics.density).toInt().coerceAtMost(h)
                exclusionRect.set(0, 0, w, headerH)
                systemGestureExclusionRects = exclusionList
            }
        }
    }

    private fun cancelChild(ev: MotionEvent) {
        val cancel = MotionEvent.obtain(ev)
        cancel.action = MotionEvent.ACTION_CANCEL
        super.dispatchTouchEvent(cancel)
        cancel.recycle()
    }

    private val fire = Runnable {
        if (armed && !fired) {
            fired = true
            // 長押しドラッグ確定時のみ親のスクロールを抑止する
            onTouchActive?.invoke(true)
            parent?.requestDisallowInterceptTouchEvent(true)
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            // ウィジェット側に押下継続をキャンセルさせる
            if (!suppressed) {
                val cancel = MotionEvent.obtain(0L, 0L, MotionEvent.ACTION_CANCEL, downX, downY, 0)
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
            }
            onLongPress?.invoke()
        }
    }

    private fun disarm() {
        armed = false
        handler.removeCallbacks(fire)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                downRawX = ev.rawX
                downRawY = ev.rawY
                lastRawX = ev.rawX
                recycleVelocityTracker()
                velocityTracker = VelocityTracker.obtain()
                trackRawMovement(ev)
                armed = true
                fired = false
                suppressedMoved = false
                gestureMode = 0
                suppressed = editingActive?.invoke() == true
                handler.removeCallbacks(fire)
                if (suppressed) {
                    // 編集中: 子に渡さず、長押しでドラッグ開始／タップで選択切替のみ受け付ける
                    onTouchActive?.invoke(true)
                    handler.postDelayed(fire, timeout)
                    return true
                }
                // 縦スクロール可能な子（ListView/ScrollView等）を持つウィジェットは、
                // ACTION_MOVE が touchSlop に達する前に Compose の verticalScroll に横取りされないよう
                // DOWN 時点で即座に親スクロールを抑止する
                if (hasVerticalScrollableChild(this)) {
                    onTouchActive?.invoke(true)
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                handler.postDelayed(fire, timeout)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                // 2本指以上のピンチ/ジェスチャー中は長押しを発火させず、親へジェスチャを解放する
                disarm()
                if (suppressed) {
                    suppressedMoved = true
                } else if (!fired && gestureMode == 0) {
                    gestureMode = 1
                    cancelChild(ev)
                    onTouchActive?.invoke(false)
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                trackRawMovement(ev)
                if (suppressed) {
                    if (!fired && (abs(ev.rawX - downRawX) > slop || abs(ev.rawY - downRawY) > slop)) {
                        disarm()
                        suppressedMoved = true
                    }
                    return true
                }
                if (fired) return true
                if (gestureMode == 3) {
                    val deltaRawX = ev.rawX - lastRawX
                    lastRawX = ev.rawX
                    if (deltaRawX != 0f) onHorizontalDrag?.invoke(-deltaRawX)
                    return true
                }
                if (gestureMode == 1) return false
                val dx = ev.rawX - downRawX
                val dy = ev.rawY - downRawY
                if (gestureMode == 0 && (abs(dx) > slop || abs(dy) > slop)) {
                    disarm()
                    if (abs(dx) > abs(dy)) {
                        if (canHorizontalDrag?.invoke() == true && onHorizontalDrag != null) {
                            // 横スワイプ: 子ウィジェットをキャンセルし、Compose 側の二重スクロールを防いで直接 hScroll を駆動
                            gestureMode = 3
                            cancelChild(ev)
                            onTouchActive?.invoke(true)
                            parent?.requestDisallowInterceptTouchEvent(true)
                            val firstDelta = ev.rawX - lastRawX
                            lastRawX = ev.rawX
                            if (firstDelta != 0f) onHorizontalDrag?.invoke(-firstDelta)
                            return true
                        }
                        gestureMode = 1
                        cancelChild(ev)
                        onTouchActive?.invoke(false)
                        parent?.requestDisallowInterceptTouchEvent(false)
                        return false
                    } else {
                        // 縦スワイプ: 子ウィジェットが縦スクロール可能な場合のみ優先、そうでなければ親へ委譲
                        val dir = if (dy < 0f) 1 else -1
                        if (canAnyChildScrollVertically(this, dir)) {
                            gestureMode = 2
                            onTouchActive?.invoke(true)
                            parent?.requestDisallowInterceptTouchEvent(true)
                        } else {
                            gestureMode = 1
                            cancelChild(ev)
                            onTouchActive?.invoke(false)
                            parent?.requestDisallowInterceptTouchEvent(false)
                            return false
                        }
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasPassedToParent = (gestureMode == 1)
                val wasHorizontal = (gestureMode == 3)
                var scrollVel = 0f
                if (wasHorizontal && ev.actionMasked == MotionEvent.ACTION_UP) {
                    trackRawMovement(ev)
                    velocityTracker?.computeCurrentVelocity(1000)
                    scrollVel = -(velocityTracker?.xVelocity ?: 0f)
                }
                recycleVelocityTracker()
                disarm()
                gestureMode = 0
                onTouchActive?.invoke(false)
                parent?.requestDisallowInterceptTouchEvent(false)
                if (wasHorizontal) {
                    onHorizontalDragEnd?.invoke(scrollVel)
                    return true
                }
                if (suppressed) {
                    suppressed = false
                    if (fired) {
                        fired = false
                    } else if (ev.actionMasked == MotionEvent.ACTION_UP && !suppressedMoved) {
                        onTapInEditing?.invoke()
                    }
                    return true
                }
                if (fired) {
                    fired = false
                    return true
                }
                if (wasPassedToParent) return false
            }
        }
        if (fired) return true // 長押し確定後のイベントはウィジェットに渡さない
        return super.dispatchTouchEvent(ev)
    }

    override fun onDetachedFromWindow() {
        disarm()
        recycleVelocityTracker()
        gestureMode = 0
        fired = false
        suppressed = false
        suppressedMoved = false
        onTouchActive?.invoke(false)
        super.onDetachedFromWindow()
    }
}
