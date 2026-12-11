package com.desierto.search;

import java.util.Objects;

public record SearchStatistics(long quiescenceNodes, long transpositionProbes, long transpositionHits,
                               long transpositionScoreHits, long transpositionCutoffs,
                               long transpositionMoveUses, long transpositionStores,
                               long betaCutoffs, long firstMoveCutoffs) {

  public static final SearchStatistics EMPTY = new SearchStatistics(0, 0, 0, 0, 0, 0, 0, 0, 0);

  public SearchStatistics minus(SearchStatistics previous) {
    Objects.requireNonNull(previous, "previous must not be null");
    return new SearchStatistics(
        quiescenceNodes - previous.quiescenceNodes,
        transpositionProbes - previous.transpositionProbes,
        transpositionHits - previous.transpositionHits,
        transpositionScoreHits - previous.transpositionScoreHits,
        transpositionCutoffs - previous.transpositionCutoffs,
        transpositionMoveUses - previous.transpositionMoveUses,
        transpositionStores - previous.transpositionStores,
        betaCutoffs - previous.betaCutoffs,
        firstMoveCutoffs - previous.firstMoveCutoffs);
  }
}
