package jp.kirin.ethereal

import java.text.Normalizer

/**
 * 検索用の正規化とトークン一致。
 * NFKC(全角→半角・半角カナ→全角) + 小文字化 + カタカナ→ひらがな にしてから部分一致。
 * 例: 「かめら」で「カメラ」、「ｇｏｏｇｌｅ」で「Google」、「カメラ」で「かめら」がヒット。
 */
object SearchUtil {
    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase()
            .map { c -> if (c in '\u30A1'..'\u30F6') (c - 0x60) else c }
            .joinToString("")

    /** 空白区切りのトークン（正規化済み） */
    fun tokens(query: String): List<String> =
        query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.map { normalize(it) }

    /** 全トークンがラベルに含まれるか（トークンが空なら常に true） */
    fun matches(label: String, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val n = normalize(label)
        return tokens.all { n.contains(it) }
    }

    fun matches(label: String, query: String): Boolean = matches(label, tokens(query))
}
