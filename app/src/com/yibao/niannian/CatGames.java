package com.yibao.niannian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** 发现-游戏的纯逻辑（无 Android 依赖，可单测）：记忆翻牌牌堆、2048 合并、扫雷布雷、叠叠乐。 */
final class CatGames {
    private CatGames() {}

    // ---------- 记忆翻牌 ----------
    /** pairs 对牌，返回洗好的牌面编号数组（每个编号出现两次）。 */
    static int[] memoryDeck(int pairs, Random rnd) {
        List<Integer> deck = new ArrayList<>();
        for (int i = 0; i < pairs; i++) { deck.add(i); deck.add(i); }
        Collections.shuffle(deck, rnd);
        int[] out = new int[deck.size()];
        for (int i = 0; i < deck.size(); i++) out[i] = deck.get(i);
        return out;
    }

    // ---------- 2048 ----------
    static final int DIR_LEFT = 0, DIR_RIGHT = 1, DIR_UP = 2, DIR_DOWN = 3;

    static class MoveResult {
        boolean changed;
        int gained;
    }

    /** 就地移动合并 4x4 棋盘，返回是否变化与得分。 */
    static MoveResult move2048(int[][] b, int dir) {
        MoveResult r = new MoveResult();
        int n = b.length;
        for (int i = 0; i < n; i++) {
            int[] line = new int[n];
            for (int j = 0; j < n; j++) line[j] = get(b, dir, i, j);
            int[] merged = mergeLine(line, r);
            for (int j = 0; j < n; j++) {
                if (get(b, dir, i, j) != merged[j]) r.changed = true;
                set(b, dir, i, j, merged[j]);
            }
        }
        return r;
    }

    private static int get(int[][] b, int dir, int i, int j) {
        int n = b.length;
        switch (dir) {
            case DIR_LEFT: return b[i][j];
            case DIR_RIGHT: return b[i][n - 1 - j];
            case DIR_UP: return b[j][i];
            default: return b[n - 1 - j][i];
        }
    }

    private static void set(int[][] b, int dir, int i, int j, int v) {
        int n = b.length;
        switch (dir) {
            case DIR_LEFT: b[i][j] = v; break;
            case DIR_RIGHT: b[i][n - 1 - j] = v; break;
            case DIR_UP: b[j][i] = v; break;
            default: b[n - 1 - j][i] = v; break;
        }
    }

    /** 一行向左压紧合并：相同相邻只合一次。 */
    static int[] mergeLine(int[] line, MoveResult r) {
        int n = line.length;
        int[] vals = new int[n];
        int m = 0;
        for (int v : line) if (v != 0) vals[m++] = v;
        int[] out = new int[n];
        int o = 0;
        for (int i = 0; i < m; i++) {
            if (i + 1 < m && vals[i] == vals[i + 1]) {
                out[o] = vals[i] * 2;
                if (r != null) r.gained += out[o];
                o++; i++;
            } else {
                out[o++] = vals[i];
            }
        }
        return out;
    }

    /** 随机空格放 2（90%）或 4（10%），无空格返回 false。 */
    static boolean spawn2048(int[][] b, Random rnd) {
        List<int[]> empty = new ArrayList<>();
        for (int i = 0; i < b.length; i++)
            for (int j = 0; j < b.length; j++)
                if (b[i][j] == 0) empty.add(new int[]{i, j});
        if (empty.isEmpty()) return false;
        int[] p = empty.get(rnd.nextInt(empty.size()));
        b[p[0]][p[1]] = rnd.nextInt(10) == 0 ? 4 : 2;
        return true;
    }

    /** 本周关「幸运四」：新数字永远是 4。 */
    static boolean spawn2048Lucky(int[][] b, Random rnd) {
        List<int[]> empty = new ArrayList<>();
        for (int i = 0; i < b.length; i++)
            for (int j = 0; j < b.length; j++)
                if (b[i][j] == 0) empty.add(new int[]{i, j});
        if (empty.isEmpty()) return false;
        int[] p = empty.get(rnd.nextInt(empty.size()));
        b[p[0]][p[1]] = 4;
        return true;
    }

    /** 本周关「连错洗牌」：只洗还没配对的牌，已配对的不动。 */
    static void shuffleUnmatched(int[] deck, boolean[] matched, Random rnd) {
        List<Integer> idx = new ArrayList<>();
        List<Integer> vals = new ArrayList<>();
        for (int i = 0; i < deck.length; i++)
            if (!matched[i]) { idx.add(i); vals.add(deck[i]); }
        Collections.shuffle(vals, rnd);
        for (int i = 0; i < idx.size(); i++) deck[idx.get(i)] = vals.get(i);
    }

    static boolean canMove2048(int[][] b) {
        int n = b.length;
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                if (b[i][j] == 0) return true;
                if (i + 1 < n && b[i][j] == b[i + 1][j]) return true;
                if (j + 1 < n && b[i][j] == b[i][j + 1]) return true;
            }
        return false;
    }

    static boolean hasTile(int[][] b, int target) {
        for (int[] row : b) for (int v : row) if (v >= target) return true;
        return false;
    }

    // ---------- 扫雷 ----------
    /** 在 rows x cols 棋盘布 mines 颗雷，避开 safeIdx 及其邻居。返回雷位 boolean[]。 */
    static boolean[] placeMines(int rows, int cols, int mines, int safeIdx, Random rnd) {
        boolean[] safe = new boolean[rows * cols];
        int sr = safeIdx / cols, sc = safeIdx % cols;
        for (int dr = -1; dr <= 1; dr++)
            for (int dc = -1; dc <= 1; dc++) {
                int r = sr + dr, c = sc + dc;
                if (r >= 0 && r < rows && c >= 0 && c < cols) safe[r * cols + c] = true;
            }
        List<Integer> cand = new ArrayList<>();
        for (int i = 0; i < rows * cols; i++) if (!safe[i]) cand.add(i);
        Collections.shuffle(cand, rnd);
        boolean[] mine = new boolean[rows * cols];
        for (int i = 0; i < Math.min(mines, cand.size()); i++) mine[cand.get(i)] = true;
        return mine;
    }

    static int neighborMines(boolean[] mine, int rows, int cols, int idx) {
        int r = idx / cols, c = idx % cols, count = 0;
        for (int dr = -1; dr <= 1; dr++)
            for (int dc = -1; dc <= 1; dc++) {
                if (dr == 0 && dc == 0) continue;
                int nr = r + dr, nc = c + dc;
                if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && mine[nr * cols + nc]) count++;
            }
        return count;
    }

    // ---------- 叠叠乐 ----------
    /**
     * 落下的方块 [curX, curX+curW] 与下层 [prevX, prevX+prevW] 的重叠部分。
     * 返回 {x, w}；完全错开（无重叠）返回 null。悬空部分被切掉。
     */
    static float[] stackOverlap(float curX, float curW, float prevX, float prevW) {
        float left = Math.max(curX, prevX);
        float right = Math.min(curX + curW, prevX + prevW);
        if (right - left <= 0) return null;
        return new float[]{left, right - left};
    }

    /** 叠叠乐关卡目标层数：第1关8层，每关+2，封顶30层。 */
    static int stackTargetLayers(int stage) {
        return Math.min(8 + Math.max(0, stage - 1) * 2, 30);
    }

    // ---------- 关卡限制（难度随关卡攀升） ----------
    /** 翻翻乐步数上限：牌对越多步数越多，但关卡越高越收紧。 */
    static int memoryStepLimit(int stage, int pairs) {
        int base = pairs * 2 + 6;
        return Math.max(pairs + 5, base - Math.max(0, stage - 1) * 2);
    }

    /** 2048 关卡目标数字：第1关128，逐关翻倍，封顶4096。 */
    static int mergeTargetTile(int stage) {
        return 1 << Math.min(6 + Math.max(1, stage), 12);
    }

    /** 2048 步数上限：目标越大步数越多，但相对目标逐关收紧。 */
    static int mergeMoveLimit(int stage) {
        int tile = mergeTargetTile(stage);
        int base = tile <= 128 ? 170 : tile <= 256 ? 300 : tile <= 512 ? 520
                : tile <= 1024 ? 900 : tile <= 2048 ? 1500 : 2400;
        // 封顶目标后继续收紧
        if (stage > 6) base = Math.max(1200, base - (stage - 6) * 120);
        return base;
    }

    /** 扫雷雷数：第1关10颗，每关+2，封顶26。 */
    static int mineCount(int stage) {
        return Math.min(8 + Math.max(1, stage) * 2, 26);
    }

    /** 扫雷时间上限（秒）：关卡越高越紧，下限120秒。 */
    static int mineTimeLimit(int stage) {
        return Math.max(120, 320 - Math.max(1, stage) * 20);
    }

    /** 叠叠乐大失误容忍次数（单次切掉超过25%宽度算一次）：关卡越高越少。 */
    static int stackMistakeLimit(int stage) {
        return Math.max(1, 6 - Math.max(1, stage));
    }

    /** 叠叠乐方块移动速度（dp/秒）：关卡越高、叠得越高越快。 */
    static float stackSpeedDp(int stage, int layers) {
        return 105f + Math.min(stage, 20) * 11f + layers * 2.2f;
    }
}
