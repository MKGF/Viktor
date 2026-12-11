package com.desierto.benchmark;

import com.desierto.domain.Board;
import com.desierto.domain.Move;
import com.desierto.domain.MoveNotation;
import com.desierto.search.AlphaBetaSearch;
import com.desierto.search.SearchLimits;
import com.desierto.search.SearchResult;
import com.desierto.uci.Fen;
import java.io.PrintStream;
import java.util.List;
import java.util.Locale;

public final class SearchPositionSuite {

  private static final int DEFAULT_DEPTH = 3;

  private SearchPositionSuite() {
  }

  public static void main(String[] args) {
    if (args.length > 1) {
      throw new IllegalArgumentException("Expected: [depth]");
    }
    int depth = args.length == 0 ? DEFAULT_DEPTH : Integer.parseInt(args[0]);
    if (depth < 1) {
      throw new IllegalArgumentException("depth must be at least 1");
    }
    run(depth, System.out);
  }

  static void run(int depth, PrintStream out) {
    out.printf("suite=search-v2 baseline=1.3.0 experimental=1.4.0 depth=%d"
        + " quiescence=true transpositions=true mvv_lva=false%n", depth);
    boolean passed = true;
    for (Position position : positions()) {
      Board board = Fen.parse(position.fen());
      SearchResult baseline = new AlphaBetaSearch(true, true, false, false)
          .findBestMove(board, new SearchLimits(depth));
      SearchResult experimental = new AlphaBetaSearch(true, true, true, false)
          .findBestMove(board, new SearchLimits(depth));
      String baselineMove = format(baseline.bestMove().orElseThrow());
      String experimentalMove = format(experimental.bestMove().orElseThrow());
      boolean baselineAccepted = position.acceptableMoves().contains(baselineMove);
      boolean experimentalAccepted = position.acceptableMoves().contains(experimentalMove);
      passed &=
          baselineAccepted && experimentalAccepted && baseline.score() == experimental.score();
      out.printf(Locale.ROOT, "position=%s category=%s fen=\"%s\" expected=%s"
              + " baseline_move=%s baseline_score_cp=%d baseline_nodes=%d baseline_accepted=%s"
              + " experimental_move=%s experimental_score_cp=%d experimental_nodes=%d"
              + " experimental_accepted=%s scores_equal=%s%n",
          position.name(), position.category(), position.fen(),
          String.join(",", position.acceptableMoves()),
          baselineMove, baseline.score(), baseline.nodes(), baselineAccepted,
          experimentalMove, experimental.score(), experimental.nodes(), experimentalAccepted,
          baseline.score() == experimental.score());
    }
    out.printf("suite_status=%s%n", passed ? "passed" : "failed");
  }

  static List<Position> positions() {
    return List.of(
        new Position("tactical-queen-capture", "tactical",
            "4k3/8/4p3/3r4/8/8/8/3QK3 w - - 0 1",
            List.of("d1f3", "d1e2", "d1g4")),
        new Position("tactical-rook-capture", "tactical",
            "4k3/8/8/8/3r4/8/8/3QK3 b - - 0 1",
            List.of("d4d1")),
        new Position("checked-king-defense", "defensive",
            "k3r3/8/8/8/8/8/8/R2QK3 w - - 0 1",
            List.of("d1e2", "e1d2", "e1f1", "e1f2")),
        new Position("checked-king-defense-black", "defensive",
            "r2qk3/8/8/8/8/8/8/K3R3 b - - 0 1",
            List.of("d8e7", "e8f8", "e8d7", "e8f7")),
        new Position("ruy-lopez-development", "strategic",
            "r1bqkbnr/1ppp1ppp/p1n5/1B2p3/4P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 2 4",
            List.of("b5a4", "b5c6", "d2d3", "d2d4", "b1c3", "f1c4")),
        new Position("ruy-lopez-black-reply", "strategic",
            "r1bqkbnr/1ppp1ppp/p7/B7/4P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 0 4",
            List.of("b7b5", "b7b6", "c7c6", "g8f6", "d7d6")),
        new Position("opposite-pawn-race", "endgame",
            "8/8/4k3/P7/4K2p/7p/8/8 w - - 0 1",
            List.of("a5a6", "e4d4", "e4e3", "e4f3")),
        new Position("opposite-pawn-race-black", "endgame",
            "8/8/4k3/P7/4K2p/7p/8/8 b - - 0 1",
            List.of("h3h2", "h4h3", "e6d6", "e6f6", "e6d7", "e6f7")));
  }

  private static String format(Move move) {
    return MoveNotation.format(move);
  }

  record Position(String name, String category, String fen, List<String> acceptableMoves) {

    Position {
      acceptableMoves = List.copyOf(acceptableMoves);
    }
  }
}
