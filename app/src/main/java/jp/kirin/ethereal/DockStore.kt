package jp.kirin.ethereal

import android.content.Context
import kotlin.math.abs

private const val EMPTY_SLOT_TOKEN = "-"

/** 改行区切りストア用の単一キー正規化（空文字・改行混入を拒否） */
internal fun sanitizeStoreKey(key: String): String? {
    val trimmed = key.trim()
    return if (trimmed.isEmpty() || '\n' in trimmed || '\r' in trimmed) null else trimmed
}

/** 改行区切り文字列から重複・空行を除いたキー一覧を復元 */
internal fun parseKeyList(raw: String?): List<String> {
    if (raw.isNullOrEmpty()) return emptyList()
    return raw.split("\n").mapNotNull { sanitizeStoreKey(it) }.distinct()
}

/** キー一覧を正規化・重複排除して改行区切り文字列へ変換 */
internal fun serializeKeyList(keys: List<String>): String =
    keys.mapNotNull { sanitizeStoreKey(it) }.distinct().joinToString("\n")

/** 固定スロット形式（空きスロットは "-"）を復元。重複キーは先勝ちで残し、totalSlots まで null で埋める */
internal fun parseSlotList(raw: String?, totalSlots: Int): List<String?> {
    val size = totalSlots.coerceAtLeast(1)
    if (raw.isNullOrEmpty()) return List(size) { null }
    val seen = HashSet<String>()
    val parsed = raw.split("\n").map { line ->
        val clean = sanitizeStoreKey(line)
        if (clean == null || clean == EMPTY_SLOT_TOKEN) {
            null
        } else if (seen.add(clean)) {
            clean
        } else {
            null
        }
    }
    return if (parsed.size >= size) parsed.take(size)
    else parsed + List(size - parsed.size) { null }
}

/** 固定スロット一覧を改行区切り文字列へ変換（空きスロットは "-" を保持して自動整列を防ぐ） */
internal fun serializeSlotList(slots: List<String?>): String {
    val seen = HashSet<String>()
    val out = slots.map { entry ->
        val clean = entry?.let { sanitizeStoreKey(it) }?.takeIf { it != EMPTY_SLOT_TOKEN }
        if (clean != null && seen.add(clean)) clean else EMPTY_SLOT_TOKEN
    }
    return out.joinToString("\n")
}

/** 指定スロットへキーを配置（空いていればそのまま、埋まっていれば最近傍の空きスロットへ）。既存位置は空にする */
internal fun placeKeyInSlots(
    slots: List<String?>,
    key: String,
    targetSlot: Int,
    totalSlots: Int
): List<String?> {
    val clean = sanitizeStoreKey(key)?.takeIf { it != EMPTY_SLOT_TOKEN } ?: return slots
    val size = maxOf(totalSlots, 1)
    val result = MutableList(maxOf(size, slots.size)) { i ->
        val cur = slots.getOrNull(i)
        if (cur == clean) null else cur
    }
    val clamped = targetSlot.coerceIn(0, size - 1)
    if (result[clamped] == null) {
        result[clamped] = clean
        return result
    }
    // ターゲットが埋まっていれば、可視範囲内で最も近い空きスロットへ置く
    val nearestEmpty = (0 until size)
        .filter { result[it] == null }
        .minByOrNull { abs(it - clamped) }
    if (nearestEmpty != null) {
        result[nearestEmpty] = clean
        return result
    }
    // 完全に満杯のときは元の配置を壊さない
    return slots
}

/** ドック内スロット間の移動・入れ替え（空きスロットへ移すと元スロットは空のまま残る＝自動整列なし） */
internal fun moveOrSwapDockSlot(slots: List<String?>, fromSlot: Int, toSlot: Int): List<String?> {
    if (fromSlot == toSlot || fromSlot !in slots.indices || toSlot !in slots.indices) return slots
    val out = slots.toMutableList()
    val tmp = out[fromSlot]
    out[fromSlot] = out[toSlot]
    out[toSlot] = tmp
    return out
}

/** ドックに置いたアプリ（固定スロット保持・自動整列なし・縦横完全独立） */
object DockStore {
    private const val PREFS = "ethereal_dock"
    private const val KEY = "keys"
    private const val KEY_LANDSCAPE = "keys_landscape"
    private const val KEY_SLOTS = "slots"
    private const val KEY_SLOTS_LANDSCAPE = "slots_landscape"

    internal fun keysPrefKey(landscape: Boolean): String = if (landscape) KEY_LANDSCAPE else KEY
    internal fun slotsPrefKey(landscape: Boolean): String = if (landscape) KEY_SLOTS_LANDSCAPE else KEY_SLOTS

    private fun readRawSlots(ctx: Context, landscape: Boolean): List<String?> {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val rawSlots = runCatching { prefs.getString(slotsPrefKey(landscape), null) }.getOrNull()
        if (rawSlots != null) {
            val lines = if (rawSlots.isEmpty()) emptyList() else rawSlots.split("\n")
            return parseSlotList(rawSlots, lines.size.coerceAtLeast(1))
        }
        // 旧形式（keys のみ）からの初回移行: 縦は keys を参照、横は keys_landscape のみ参照（縦へフォールバックしない）
        return list(ctx, landscape)
    }

    fun list(ctx: Context, landscape: Boolean = false): List<String> =
        parseKeyList(runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(keysPrefKey(landscape), "") }.getOrNull())

    fun slots(ctx: Context, totalSlots: Int, landscape: Boolean = false): List<String?> {
        val size = totalSlots.coerceAtLeast(1)
        val raw = readRawSlots(ctx, landscape)
        return if (raw.size >= size) raw.take(size) else raw + List(size - raw.size) { null }
    }

    fun setSlots(ctx: Context, slots: List<String?>, landscape: Boolean = false) {
        val existing = readRawSlots(ctx, landscape)
        // スロット数を一時的に減らした場合でも、範囲外にあった既存スロットは後ろに温存する
        val merged = if (existing.size > slots.size) {
            val headSet = slots.filterNotNull().toSet()
            slots + existing.drop(slots.size).map { if (it in headSet) null else it }
        } else {
            slots
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(slotsPrefKey(landscape), serializeSlotList(merged))
            .putString(keysPrefKey(landscape), serializeKeyList(merged.filterNotNull()))
            .apply()
    }

    /** 指定スロットまたは最近傍の空きスロットへ配置する。満杯で配置できなかった場合は false を返す */
    fun placeAt(ctx: Context, key: String, slotIndex: Int, totalSlots: Int, landscape: Boolean = false): Boolean {
        val clean = sanitizeStoreKey(key)?.takeIf { it != EMPTY_SLOT_TOKEN } ?: return false
        val cur = slots(ctx, totalSlots, landscape)
        val next = placeKeyInSlots(cur, clean, slotIndex, totalSlots)
        if (clean !in next.take(totalSlots.coerceAtLeast(1))) return false
        setSlots(ctx, next, landscape)
        return true
    }

    fun moveSlot(ctx: Context, fromSlot: Int, toSlot: Int, totalSlots: Int, landscape: Boolean = false) {
        val cur = slots(ctx, totalSlots, landscape)
        setSlots(ctx, moveOrSwapDockSlot(cur, fromSlot, toSlot), landscape)
    }

    fun setList(ctx: Context, keys: List<String>, landscape: Boolean = false) {
        val cleanKeys = keys.mapNotNull { sanitizeStoreKey(it)?.takeIf { k -> k != EMPTY_SLOT_TOKEN } }.distinct()
        val keepSet = cleanKeys.toSet()
        val cur = readRawSlots(ctx, landscape).toMutableList()
        // 外されたキーだけ null にして既存のスロット位置を維持（自動整列しない）
        for (i in cur.indices) {
            if (cur[i] != null && cur[i] !in keepSet) cur[i] = null
        }
        val present = cur.filterNotNull().toSet()
        for (k in cleanKeys) {
            if (k in present) continue
            val emptyIdx = cur.indexOfFirst { it == null }
            if (emptyIdx >= 0) cur[emptyIdx] = k else cur.add(k)
        }
        setSlots(ctx, cur, landscape)
    }

    fun setInDock(ctx: Context, key: String, inDock: Boolean, landscape: Boolean = false) {
        val clean = sanitizeStoreKey(key)?.takeIf { it != EMPTY_SLOT_TOKEN } ?: return
        val cur = readRawSlots(ctx, landscape).toMutableList()
        if (inDock) {
            if (cur.contains(clean)) return
            val emptyIdx = cur.indexOfFirst { it == null }
            if (emptyIdx >= 0) cur[emptyIdx] = clean else cur.add(clean)
        } else {
            // 外した場所を空きスロットのまま残す（後ろを詰めない）
            for (i in cur.indices) {
                if (cur[i] == clean) cur[i] = null
            }
        }
        setSlots(ctx, cur, landscape)
    }
}

