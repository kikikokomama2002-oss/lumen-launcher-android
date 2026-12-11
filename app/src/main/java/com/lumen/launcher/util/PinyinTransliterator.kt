package com.lumen.launcher.util

import java.text.Normalizer
import kotlin.math.max

/**
 * Zero-dependency fuzzy + Pinyin-agnostic search matcher.
 * Supports:
 * 1) Exact substring & prefix priority
 * 2) CamelCase / word-initial matching ("ws" -> "WhatsApp", "ytm" -> "YouTube Music")
 * 3) Pinyin transliteration & initial matching for common CJK app names ("wx" / "weixin" -> "微信")
 * 4) Fuzzy character-sequence matching with gap penalty
 */
object PinyinTransliterator {

    private val commonCjkToPinyin: Map<Char, String> = mapOf(
        '微' to "wei", '信' to "xin", '支' to "zhi", '付' to "fu", '宝' to "bao",
        '淘' to "tao", '京' to "jing", '东' to "dong", '美' to "mei", '团' to "tuan",
        '高' to "gao", '德' to "de", '地' to "di", '图' to "tu", '百' to "bai",
        '度' to "du", '网' to "wang", '易' to "yi", '云' to "yun", '音' to "yin",
        '乐' to "le", '抖' to "dou", '哔' to "bi", '哩' to "li", '知' to "zhi",
        '乎' to "hu", '小' to "xiao", '红' to "hong", '书' to "shu", '相' to "xiang",
        '机' to "ji", '设' to "she", '置' to "zhi", '电' to "dian", '话' to "hua",
        '短' to "duan", '日' to "ri", '历' to "li", '时' to "shi", '钟' to "zhong",
        '天' to "tian", '气' to "qi", '文' to "wen", '件' to "jian", '飞' to "fei",
        '飞' to "fei", '钉' to "ding", '企' to "qi", '业' to "ye", '邮' to "you",
        '箱' to "xiang", '浏' to "liu", '览' to "lan", '器' to "qi", '视' to "shi",
        '频' to "pin", '备' to "bei", '忘' to "wang", '录' to "lu", '计' to "ji",
        '算' to "suan", '买' to "mai", '菜' to "cai", '打' to "da", '车' to "che",
        '银' to "yin", '行' to "hang", '快' to "kuai", '递' to "di", '笔' to "bi",
        '记' to "ji", '阅' to "yue", '读' to "du", '翻' to "fan", '译' to "yi",
        '健' to "jian", '康' to "kang", '运' to "yun", '动' to "dong", '商' to "shang",
        '店' to "dian", '游' to "you", '戏' to "xi", '联' to "lian", '系' to "xi",
        '人' to "ren", '桌' to "zhuo", '面' to "mian", '壁' to "bi", '纸' to "zhi"
    )

    fun toSearchForms(input: String): List<String> {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .trim()
        val forms = mutableListOf(normalized)

        // Word initials (e.g. "Google Maps" -> "gm")
        val initials = normalized.split(Regex("[\\s._-]+"))
            .filter { it.isNotEmpty() }
            .map { it.first() }
            .joinToString("")
        if (initials.length > 1) forms += initials

        // Pinyin full & initials
        val fullPinyin = StringBuilder()
        val pinyinInitials = StringBuilder()
        var hasCjk = false
        for (ch in normalized) {
            val py = commonCjkToPinyin[ch]
            if (py != null) {
                hasCjk = true
                fullPinyin.append(py)
                pinyinInitials.append(py.first())
            } else if (ch in 'a'..'z' || ch in '0'..'9') {
                fullPinyin.append(ch)
                pinyinInitials.append(ch)
            }
        }
        if (hasCjk) {
            forms += fullPinyin.toString()
            forms += pinyinInitials.toString()
        }
        return forms.distinct()
    }

    /**
     * Returns match score (> 0) or null if query does not match candidate.
     */
    fun scoreMatch(queryRaw: String, candidateRaw: String): Int? {
        val query = Normalizer.normalize(queryRaw, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase()
            .trim()
        if (query.isEmpty()) return 100

        val forms = toSearchForms(candidateRaw)
        var best: Int? = null

        for (form in forms) {
            if (form == query) {
                best = max(best ?: 0, 1000)
            } else if (form.startsWith(query)) {
                best = max(best ?: 0, 850 - (form.length - query.length))
            } else {
                val idx = form.indexOf(query)
                if (idx >= 0) {
                    best = max(best ?: 0, 700 - idx * 8)
                } else {
                    val fuzzy = fuzzySubsequenceScore(query, form)
                    if (fuzzy != null) {
                        best = max(best ?: 0, fuzzy)
                    }
                }
            }
        }
        return best
    }

    private fun fuzzySubsequenceScore(query: String, target: String): Int? {
        if (query.length > target.length) return null
        var qi = 0
        var ti = 0
        var gaps = 0
        var firstMatch = -1
        while (qi < query.length && ti < target.length) {
            if (query[qi] == target[ti]) {
                if (firstMatch == -1) firstMatch = ti
                qi++
            } else if (firstMatch != -1) {
                gaps++
            }
            ti++
        }
        if (qi < query.length) return null
        val score = 450 - gaps * 12 - (firstMatch * 6)
        return if (score > 120) score else null
    }
}
