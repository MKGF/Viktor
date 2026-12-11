package com.desierto.benchmark;

import com.desierto.EngineInfo;
import com.desierto.domain.Board;
import com.desierto.domain.Color;
import com.desierto.domain.DrawDetector;
import com.desierto.domain.LegalMove;
import com.desierto.domain.MoveGenerator;
import com.desierto.domain.MoveNotation;
import com.desierto.search.AlphaBetaSearch;
import com.desierto.search.SearchLimits;
import com.desierto.search.SearchResult;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class SearchMatchBenchmark {

  private static final String BASELINE = "1.3.0";
  private static final List<String> OPENING = List.of("e2e4", "e7e5", "g1f3", "b8c6");

  private SearchMatchBenchmark() {
  }

  public static void main(String[] args) {
    run(Config.fromArgs(args), System.out);
  }

  static Summary run(Config config, PrintStream out) {
    Objects.requireNonNull(config, "config must not be null");
    Objects.requireNonNull(out, "out must not be null");
    out.printf(Locale.ROOT,
        "timestamp_utc=%s baseline=%s experimental=%s java=%s vm=%s os=%s arch=%s"
            + " cpus=%d depth=%d time_control=fixed_depth max_plies=%d pairs=%d"
            + " quiescence=true transpositions=true mvv_lva=false"
            + " opening=%s adjudication=threefold,50-move,75-move,insufficient-material,max-plies%n",
        Instant.now(), BASELINE + "-behavior", EngineInfo.name(),
        System.getProperty("java.version"),
        System.getProperty("java.vm.name"), System.getProperty("os.name"),
        System.getProperty("os.arch"), Runtime.getRuntime().availableProcessors(),
        config.depth(), config.maxPlies(), config.pairs(), String.join(" ", OPENING));
    out.printf("jvm_args=%s%n", ManagementFactory.getRuntimeMXBean().getInputArguments());

    int baselineWins = 0;
    int draws = 0;
    int baselineLosses = 0;
    int games = 0;
    for (int pair = 1; pair <= config.pairs(); pair++) {
      for (boolean baselineWhite : new boolean[]{true, false}) {
        GameResult result = playGame(config, baselineWhite);
        games++;
        if (result.baselineScore() == 1.0) {
          baselineWins++;
        } else if (result.baselineScore() == 0.5) {
          draws++;
        } else {
          baselineLosses++;
        }
        out.printf(Locale.ROOT,
            "pair=%d baseline_color=%s result=%s reason=%s plies=%d baseline_score=%.1f"
                + " moves=%s%n",
            pair, baselineWhite ? "white" : "black", result.result(), result.reason(),
            result.plies(), result.baselineScore(), String.join(" ", result.moves()));
      }
    }
    double scoreRate = (baselineWins + draws * 0.5) / games;
    Summary summary = new Summary(games, baselineWins, draws, baselineLosses, scoreRate);
    out.printf(Locale.ROOT, "summary games=%d baseline_wins=%d draws=%d baseline_losses=%d"
            + " baseline_score_rate=%.3f%n",
        summary.games(), summary.baselineWins(), summary.draws(), summary.baselineLosses(),
        summary.baselineScoreRate());
    return summary;
  }

  private static GameResult playGame(Config config, boolean baselineWhite) {
    Board board = Board.standard();
    MoveGenerator generator = new MoveGenerator();
    for (String move : OPENING) {
      board.makeMove(
          MoveNotation.find(move, generator.generateLegalMoves(board, board.getSideToMove()))
              .orElseThrow(() -> new IllegalStateException("Invalid match opening move: " + move)));
    }
    AlphaBetaSearch baseline = new AlphaBetaSearch(true, true, false, false);
    AlphaBetaSearch experimental = new AlphaBetaSearch(true, true, true, false);
    List<String> movesPlayed = new ArrayList<>(OPENING);
    while (movesPlayed.size() < config.maxPlies()) {
      List<LegalMove> legalMoves = generator.generateLegalMoveApplications(board,
          board.getSideToMove());
      GameResult terminal = terminalResult(board, generator, legalMoves, baselineWhite,
          movesPlayed);
      if (terminal != null) {
        return terminal;
      }
      boolean baselineToMove = baselineWhite == (board.getSideToMove() == Color.WHITE);
      AlphaBetaSearch search = baselineToMove ? baseline : experimental;
      SearchResult result = search.findBestMove(board, new SearchLimits(config.depth()));
      var move = result.bestMove().orElseThrow(
          () -> new IllegalStateException("Search returned no move in a non-terminal position"));
      movesPlayed.add(MoveNotation.format(move));
      board.makeMove(move);
    }
    return new GameResult("draw", "max-plies", movesPlayed.size(), 0.5, List.copyOf(movesPlayed));
  }

  private static GameResult terminalResult(Board board, MoveGenerator generator,
      List<LegalMove> legalMoves, boolean baselineWhite, List<String> moves) {
    if (legalMoves.isEmpty()) {
      if (!generator.isKingInCheck(board, board.getSideToMove())) {
        return new GameResult("draw", "stalemate", moves.size(), 0.5, List.copyOf(moves));
      }
      boolean baselineWon = (board.getSideToMove() == Color.BLACK) == baselineWhite;
      return new GameResult(baselineWon ? "baseline-win" : "baseline-loss",
          "checkmate", moves.size(), baselineWon ? 1.0 : 0.0, List.copyOf(moves));
    }
    if (DrawDetector.isDeadByInsufficientMaterial(board)) {
      return new GameResult("draw", "insufficient-material", moves.size(), 0.5, List.copyOf(moves));
    }
    if (DrawDetector.isThreefoldRepetitionDraw(board, generator)) {
      return new GameResult("draw", "threefold-repetition", moves.size(), 0.5, List.copyOf(moves));
    }
    if (DrawDetector.isSeventyFiveMoveDraw(board, generator)) {
      return new GameResult("draw", "seventy-five-move-rule", moves.size(), 0.5,
          List.copyOf(moves));
    }
    if (DrawDetector.canClaimFiftyMoves(board)
        || board.getHalfmoveClock() == 99 && legalMoves.stream()
        .anyMatch(move -> DrawDetector.canClaimFiftyMovesAfter(board, move.move()))) {
      return new GameResult("draw", "fifty-move-claim", moves.size(), 0.5, List.copyOf(moves));
    }
    return null;
  }

  record Config(int pairs, int depth, int maxPlies) {

    Config {
      if (pairs < 1 || depth < 1 || maxPlies < OPENING.size()) {
        throw new IllegalArgumentException(
            "pairs and depth must be positive; maxPlies must cover the opening");
      }
    }

    static Config fromArgs(String[] args) {
      if (args.length == 0) {
        return new Config(2, 3, 80);
      }
      if (args.length != 3) {
        throw new IllegalArgumentException("Expected: pairs depth maxPlies");
      }
      return new Config(Integer.parseInt(args[0]), Integer.parseInt(args[1]),
          Integer.parseInt(args[2]));
    }
  }

  record Summary(int games, int baselineWins, int draws, int baselineLosses,
                 double baselineScoreRate) {

  }

  private record GameResult(String result, String reason, int plies, double baselineScore,
                            List<String> moves) {

  }
}
