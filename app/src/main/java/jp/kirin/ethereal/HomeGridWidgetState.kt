package jp.kirin.ethereal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * HomeGrid と HomeGridWidgetLayer 間で共有するウィジェット編集・ドラッグ・未配置状態ホルダー。
 * editingWidgetState / pendingLocalState は画面回転維持のため rememberSaveable から注入する。
 */
@Stable
internal class HomeGridWidgetState(
    val editingWidgetState: MutableState<Int?>,
    val pendingLocalState: MutableState<Int?>,
    val pendingGridUndoState: MutableState<GridUndo?>,
    val pendingUndoState: MutableState<Int?>,
    val undoDeletedGridState: MutableState<Pair<Int, WidgetGrid>?>,
    val dragOverTrashState: MutableState<Boolean>,
    val draggingWidgetState: MutableState<Int?>,
    val widgetTouchActiveState: MutableState<Boolean>,
    val dragConflictWidgetState: MutableState<Int?>,
    val dragConflictPartnerState: MutableState<Int?>,
    val lockedMenuWidgetState: MutableState<Int?>,
    val resizingWidgetState: MutableState<Int?>,
    val pendingRectState: MutableState<WidgetGrid?>,
    val pendingFreeState: MutableState<Offset>,
    val pendingDragState: MutableState<Boolean>,
    val pendingConflictState: MutableState<Int?>,
    val pendingCandState: MutableState<WidgetGrid?>,
    val pendingCoordsState: MutableState<LayoutCoordinates?>,
    val dragPreviewCandState: MutableState<WidgetGrid?>,
    val dragRects: MutableMap<Int, WidgetGrid>,
    val dragFreeW: MutableMap<Int, Offset>,
    val shieldStartRects: MutableMap<Int, WidgetGrid>,
    val widgetRootOrigin: MutableMap<Int, Offset>,
    val widgetCoords: MutableMap<Int, LayoutCoordinates>,
    val latestRects: Map<Int, WidgetGrid>,
    val latestColumns: IntArray,
    val iconCells: Set<Long>
)

@Composable
internal fun rememberHomeGridWidgetState(
    latestRects: MutableMap<Int, WidgetGrid>,
    latestColumns: IntArray,
    iconCells: HashSet<Long>
): HomeGridWidgetState {
    val editingWidgetState = rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingLocalState = rememberSaveable { mutableStateOf<Int?>(null) }
    val pendingGridUndoState = remember { mutableStateOf<GridUndo?>(null) }
    val pendingUndoState = remember { mutableStateOf<Int?>(null) }
    val undoDeletedGridState = remember { mutableStateOf<Pair<Int, WidgetGrid>?>(null) }
    val dragOverTrashState = remember { mutableStateOf(false) }
    val draggingWidgetState = remember { mutableStateOf<Int?>(null) }
    val widgetTouchActiveState = remember { mutableStateOf(false) }
    val dragConflictWidgetState = remember { mutableStateOf<Int?>(null) }
    val dragConflictPartnerState = remember { mutableStateOf<Int?>(null) }
    val lockedMenuWidgetState = remember { mutableStateOf<Int?>(null) }
    val resizingWidgetState = remember { mutableStateOf<Int?>(null) }
    val pendingRectState = remember { mutableStateOf<WidgetGrid?>(null) }
    val pendingFreeState = remember { mutableStateOf(Offset.Zero) }
    val pendingDragState = remember { mutableStateOf(false) }
    val pendingConflictState = remember { mutableStateOf<Int?>(null) }
    val pendingCandState = remember { mutableStateOf<WidgetGrid?>(null) }
    val pendingCoordsState = remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dragPreviewCandState = remember { mutableStateOf<WidgetGrid?>(null) }
    val dragRects = remember { mutableStateMapOf<Int, WidgetGrid>() }
    val dragFreeW = remember { mutableStateMapOf<Int, Offset>() }
    val shieldStartRects = remember { mutableMapOf<Int, WidgetGrid>() }
    val widgetRootOrigin = remember { mutableStateMapOf<Int, Offset>() }
    val widgetCoords = remember { mutableStateMapOf<Int, LayoutCoordinates>() }
    return remember {
        HomeGridWidgetState(
            editingWidgetState, pendingLocalState, pendingGridUndoState, pendingUndoState,
            undoDeletedGridState, dragOverTrashState, draggingWidgetState, widgetTouchActiveState,
            dragConflictWidgetState, dragConflictPartnerState, lockedMenuWidgetState, resizingWidgetState,
            pendingRectState, pendingFreeState, pendingDragState, pendingConflictState,
            pendingCandState, pendingCoordsState, dragPreviewCandState, dragRects, dragFreeW, shieldStartRects,
            widgetRootOrigin, widgetCoords, latestRects, latestColumns, iconCells
        )
    }
}
