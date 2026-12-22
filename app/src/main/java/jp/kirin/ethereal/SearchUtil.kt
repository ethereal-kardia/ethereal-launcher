package jp.kirin.ethereal

import java.text.Normalizer

/**
 * 検索用の正規化とトークン一致。
 * NFKC(全角→半角・半角カナ→全角) + 小文字化 + カタカナ→ひらがな にしてから部分一致。
 * 例: 「かめら」で「カメラ」、「ｇｏｏｇｌｅ」で「Google」、「カメラ」で「かめら」がヒット。
 */
object SearchUtil {
    private val WS_REGEX = Regex("\\s+")

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFKC).lowercase(java.util.Locale.ROOT)
            .map { c -> if (c in '\u30A1'..'\u30F6') (c - 0x60) else c }
            .joinToString("")

    /** 空白区切りのトークン（全角スペースもNFKC正規化してから分割） */
    fun tokens(query: String): List<String> =
        normalize(query).trim().split(WS_REGEX).filter { it.isNotEmpty() }

    /** 全トークンがラベルに含まれるか（トークンが空なら常に true） */
    fun matches(label: String, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val n = normalize(label)
        return tokens.all { n.contains(it) }
    }

    fun matches(label: String, query: String): Boolean = matches(label, tokens(query))

    /**
     * 一致の強さで並べ替えるためのスコア（小さいほど上位）。一致しなければ Int.MAX_VALUE。
     * ラベル先頭がトークンで始まる = 0、単語の区切り直後 = 1、それ以外の部分一致 = 2 の合計。
     */
    fun rank(label: String, tokens: List<String>): Int {
        if (tokens.isEmpty()) return 0
        val n = normalize(label)
        var score = 0
        for (t in tokens) {
            val i = n.indexOf(t)
            if (i < 0) return Int.MAX_VALUE
            score += when {
                i == 0 -> 0
                n[i - 1] == ' ' || n[i - 1] == '-' || n[i - 1] == '_' || n[i - 1] == '.' -> 1
                else -> 2
            }
        }
        return score
    }
}
