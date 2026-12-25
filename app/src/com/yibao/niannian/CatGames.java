package com.yibao.niannian;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** 发现-游戏的纯逻辑（无 Android 依赖，可单测）：记忆翻牌牌堆、2048 合并、扫雷布雷。 */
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

    // ---------- 点小猫 ----------
    /** 剩余秒数越少小猫冒头越快：900ms -> 450ms。 */
    static int whackIntervalMs(int secondsLeft, int totalSeconds) {
        if (totalSeconds <= 0) return 600;
        float ratio = Math.max(0f, Math.min(1f, (float) secondsLeft / totalSeconds));
        return Math.round(450 + 450 * ratio);
    }
}
