package com.desierto.search;

final class TranspositionTable {

  static final int DEFAULT_CAPACITY = 1 << 16;

  enum Bound {
    EXACT, LOWER, UPPER
  }

  record Entry(long key, int depth, int ply, int score, Bound bound, MoveKey bestMove) {

    boolean canCutOff(int alpha, int beta) {
      return bound == Bound.EXACT
          || bound == Bound.LOWER && score >= beta
          || bound == Bound.UPPER && score <= alpha;
    }
  }

  private final Entry[] entries;

  TranspositionTable(int capacity) {
    if (capacity < 1 || (capacity & (capacity - 1)) != 0) {
      throw new IllegalArgumentException("capacity must be a positive power of two");
    }
    entries = new Entry[capacity];
  }

  Entry find(long key, int depth, int ply) {
    Entry entry = find(key);
    if (entry == null || entry.depth() != depth || entry.ply() != ply) {
      return null;
    }
    return entry;
  }

  Entry find(long key) {
    Entry entry = entries[index(key)];
    if (entry == null || entry.key() != key) {
      return null;
    }
    return entry;
  }

  void store(long key, int depth, int ply, int score, int alpha, int beta) {
    store(key, depth, ply, score, alpha, beta, null);
  }

  void store(long key, int depth, int ply, int score, int alpha, int beta, MoveKey bestMove) {
    Bound bound = score <= alpha ? Bound.UPPER : score >= beta ? Bound.LOWER : Bound.EXACT;
    entries[index(key)] = new Entry(key, depth, ply, score, bound, bestMove);
  }

  private int index(long key) {
    return (int) (key ^ (key >>> 32)) & (entries.length - 1);
  }
}
