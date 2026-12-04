package com.campus.lostfound.service.match;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 轻量中文文本相似度工具。
 *
 * <p>校园失物描述普遍很短（十几个字），且夹杂数字、型号，直接引入分词器（HanLP/jieba）
 * 收益有限、部署成本高。这里采用<b>字符二元组（bigram）集合 + Jaccard 系数</b>：
 * 无需词典即可捕捉中文词序信息，"黑色华为耳机" 与 "华为黑色蓝牙耳机" 能得到较高相似度。</p>
 */
public final class TextSimilarity {

    /** 中文停用词与无区分度的通用词，参与匹配反而会拉高误匹配率。 */
    private static final Set<String> STOP_CHARS = Set.of(
            "的", "了", "是", "在", "有", "和", "与", "我", "你", "他", "她", "它",
            "一个", "一只", "一部", "个", "把", "被", "很", "也", "都", "就", "着",
            "不", "没", "丢", "拾", "捡", "失", "找", "到", "请", "求", "帮", "忙", "谢谢");

    private TextSimilarity() {
    }

    /**
     * 归一化：全角转半角、英文小写、去除标点与空白。
     */
    public static String normalize(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            if (c == '\u3000') {
                continue;
            }
            char ch = c;
            if (c >= '\uFF01' && c <= '\uFF5E') {
                ch = (char) (c - 0xFEE0);
            }
            if (Character.isLetterOrDigit(ch)) {
                sb.append(Character.toLowerCase(ch));
            }
        }
        return sb.toString();
    }

    /**
     * 生成字符二元组集合；单字文本退化为单字集合。
     */
    public static Set<String> bigrams(String text) {
        String normalized = normalize(text);
        Set<String> grams = new HashSet<>();
        if (normalized.isEmpty()) {
            return grams;
        }
        if (normalized.length() == 1) {
            grams.add(normalized);
            return grams;
        }
        for (int i = 0; i < normalized.length() - 1; i++) {
            grams.add(normalized.substring(i, i + 2));
        }
        return grams;
    }

    /**
     * Jaccard 相似度：交集 / 并集，取值 [0,1]。
     */
    public static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0d;
        }
        int intersection = 0;
        Set<String> smaller = a.size() <= b.size() ? a : b;
        Set<String> larger = a.size() <= b.size() ? b : a;
        for (String gram : smaller) {
            if (larger.contains(gram)) {
                intersection++;
            }
        }
        int union = a.size() + b.size() - intersection;
        return union == 0 ? 0d : (double) intersection / union;
    }

    /**
     * 文本相似度：标题权重更高，描述补充细节。
     */
    public static double similarity(String titleA, String titleB, String descA, String descB) {
        double titleSim = mixedSimilarity(titleA, titleB);
        double descSim = mixedSimilarity(descA, descB);
        return clamp(0.65 * titleSim + 0.35 * descSim);
    }

    /**
     * 动作词：失物用「丢失」，招领用「拾到」，这类差异由信息类型决定，
     * 与「是不是同一件物品」无关，参与计算只会无谓拉低相似度，需先剥离。
     */
    private static final String[] ACTION_WORDS = {
            "丢失", "遗失", "拾到", "捡到", "捡拾", "拾获", "寻找", "寻物启事",
            "招领启事", "失物招领", "失物", "招领"
    };

    /**
     * 综合相似度：Dice 系数 + 最长公共子序列（LCS）比例。
     *
     * <p>单纯用 Jaccard 会被「并集」惩罚：短标题补上一两个修饰词就会显著拉低分数。
     * Dice 只按两段文本的总长度归一化，LCS 则能识别「黑色蓝牙耳机」这类连续公共片段，
     * 即便中间夹着「华为 / 无线」等差异词也不会断裂。两者按 45:55 融合，
     * 既保留词序信息，又对增删修饰词更宽容。</p>
     */
    public static double mixedSimilarity(String a, String b) {
        String na = stripActionWords(normalize(a));
        String nb = stripActionWords(normalize(b));
        if (na.isEmpty() || nb.isEmpty()) {
            return 0d;
        }
        if (na.equals(nb)) {
            return 1d;
        }
        double dice = dice(bigrams(na), bigrams(nb));
        double lcs = lcsRatio(na, nb);
        return clamp(0.45 * dice + 0.55 * lcs);
    }

    /**
     * 剥离动作词，让「丢失黑色耳机」与「拾到黑色耳机」回到同一语义起点。
     */
    public static String stripActionWords(String normalized) {
        String result = normalized;
        for (String word : ACTION_WORDS) {
            result = result.replace(word, "");
        }
        return result;
    }

    /**
     * Dice 系数：2|A∩B| / (|A|+|B|)，比 Jaccard 对长度差异更宽容。
     */
    public static double dice(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0d;
        }
        int intersection = 0;
        Set<String> smaller = a.size() <= b.size() ? a : b;
        Set<String> larger = a.size() <= b.size() ? b : a;
        for (String gram : smaller) {
            if (larger.contains(gram)) {
                intersection++;
            }
        }
        return (double) (2 * intersection) / (a.size() + b.size());
    }

    /** LCS 计算的最大长度，避免长描述带来的 O(n·m) 开销。 */
    private static final int LCS_MAX_LENGTH = 120;

    /**
     * 最长公共子序列占两段文本总长度的比例，取值 [0,1]。
     */
    public static double lcsRatio(String a, String b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0d;
        }
        String x = a.length() > LCS_MAX_LENGTH ? a.substring(0, LCS_MAX_LENGTH) : a;
        String y = b.length() > LCS_MAX_LENGTH ? b.substring(0, LCS_MAX_LENGTH) : b;

        int[] prev = new int[y.length() + 1];
        int[] cur = new int[y.length() + 1];
        for (int i = 1; i <= x.length(); i++) {
            for (int j = 1; j <= y.length(); j++) {
                cur[j] = x.charAt(i - 1) == y.charAt(j - 1)
                        ? prev[j - 1] + 1
                        : Math.max(prev[j], cur[j - 1]);
            }
            int[] swap = prev;
            prev = cur;
            cur = swap;
            java.util.Arrays.fill(cur, 0);
        }
        int lcs = prev[y.length()];
        return (double) (2 * lcs) / (x.length() + y.length());
    }

    /**
     * 提取文本中的关键词（去停用词后的二元组），用于生成可读的匹配理由。
     */
    public static Set<String> keywords(String text) {
        Set<String> grams = bigrams(text);
        Set<String> result = new HashSet<>();
        for (String gram : grams) {
            if (!STOP_CHARS.contains(gram) && !STOP_CHARS.contains(gram.substring(0, 1))) {
                result.add(gram);
            }
        }
        return result;
    }

    public static double clamp(double value) {
        if (value < 0d) {
            return 0d;
        }
        return Math.min(value, 1d);
    }

    public static double round(double value, int scale) {
        double factor = Math.pow(10, scale);
        return Math.round(value * factor) / factor;
    }
}
