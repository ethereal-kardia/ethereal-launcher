package jp.kirin.ethereal

/** 1セルを4サブ単位に分割した座標系（1/4グリッド配置用）。WidgetGrid の col/row/spanX/spanY はこの単位。 */
const val GRID_SUB = 4

data class WidgetGrid(val col: Int, val row: Int, val spanX: Int, val spanY: Int)

/**
 * ウィジェットIDが横画面所属かを判定する純粋関数。
 * 明示保存された land_<id> があればそれを優先し、旧バージョンからの移行時は
 * 縦座標(grid_<id>)があれば縦専用(false)、横座標(grid_L_<id>)のみなら横専用(true)、どちらも無ければ縦(false)とする。
 */
internal fun resolveWidgetLandscape(
    savedLand: Boolean?,
    hasPortraitGrid: Boolean,
    hasLandscapeGrid: Boolean
): Boolean = when {
    savedLand != null -> savedLand
    hasPortraitGrid -> false
    hasLandscapeGrid -> true
    else -> false
}

/**
 * ウィジェット追加フロー完了時の所属向きを決定する純粋関数。
 * バインド開始時に保存した向き（pendingLandscape）があれば最優先で採用し、
 * 無ければ現在の画面向き（currentLandscape）へフォールバックする。
 */
internal fun resolvePendingWidgetLandscape(
    pendingLandscape: Boolean?,
    currentLandscape: Boolean
): Boolean = pendingLandscape ?: currentLandscape