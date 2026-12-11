package com.desierto.benchmark;

import com.desierto.domain.Board;
import com.desierto.domain.Move;
import com.desierto.domain.MoveNotation;
import com.desierto.search.AlphaBetaSearch;
import com.desierto.search.SearchLimits;
import com.desierto.search.SearchResult;
import com.desierto.uci.Fen;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SearchMoveOrderingBenchmark {

  private SearchMoveOrderingBenchmark() {
  }

  public static void main(String[] args) {
    run(Config.fromArgs(args), System.out);
  }

  static void run(Config config, PrintStream out) {
    out.printf("benchmark=move-ordering-v1 depth=%d warmups=%d samples=%d"
            + " baseline=mvv_lva_disabled experimental=mvv_lva_enabled%n",
        config.depth(), config.warmups(), config.samples());
    out.printf("java=%s java_vendor=%s os=%s os_version=%s arch=%s cpus=%d%n",
        System.getProperty("java.version"), System.getProperty("java.vendor"),
        System.getProperty("os.name"), System.getProperty("os.version"),
        System.getProperty("os.arch"), Runtime.getRuntime().availableProcessors());
    boolean passed = true;
    for (SearchPositionSuite.Position position : SearchPositionSuite.positions()) {
      List<Double> baselineMillis = new ArrayList<>();
      List<Double> mvvLvaMillis = new ArrayList<>();
      List<Long> baselineNodes = new ArrayList<>();
      List<Long> mvvLvaNodes = new ArrayList<>();
      for (int i = 0; i < config.warmups(); i++) {
        search(position, config.depth(), false);
        search(position, config.depth(), true);
      }

      for (int sample = 1; sample <= config.samples(); sample++) {
        Measurement baseline;
        Measurement mvvLva;
        if (sample % 2 == 1) {
          baseline = measure(position, config.depth(), false);
          mvvLva = measure(position, config.depth(), true);
        } else {
          mvvLva = measure(position, config.depth(), true);
          baseline = measure(position, config.depth(), false);
        }
        String baselineMove = format(baseline.result().bestMove().orElseThrow());
        String mvvLvaMove = format(mvvLva.result().bestMove().orElseThrow());
        boolean scoresEqual = baseline.result().score() == mvvLva.result().score();
        boolean baselineAccepted = position.acceptableMoves().contains(baselineMove);
        boolean mvvLvaAccepted = position.acceptableMoves().contains(mvvLvaMove);
        passed &= scoresEqual && baselineAccepted && mvvLvaAccepted;
        baselineMillis.add(baseline.millis());
        mvvLvaMillis.add(mvvLva.millis());
        baselineNodes.add(baseline.result().nodes());
        mvvLvaNodes.add(mvvLva.result().nodes());
        out.printf(Locale.ROOT, "position=%s sample=%d baseline_move=%s baseline_score_cp=%d"
                + " baseline_nodes=%d baseline_ms=%.3f baseline_accepted=%s"
                + " mvv_lva_move=%s mvv_lva_score_cp=%d mvv_lva_nodes=%d mvv_lva_ms=%.3f"
                + " mvv_lva_accepted=%s scores_equal=%s%n",
            position.name(), sample, baselineMove, baseline.result().score(),
            baseline.result().nodes(), baseline.millis(), baselineAccepted,
            mvvLvaMove, mvvLva.result().score(), mvvLva.result().nodes(), mvvLva.millis(),
            mvvLvaAccepted, scoresEqual);
      }
      out.printf(Locale.ROOT, "position=%s baseline_median_nodes=%.0f baseline_median_ms=%.3f"
              + " mvv_lva_median_nodes=%.0f mvv_lva_median_ms=%.3f%n",
          position.name(), medianLong(baselineNodes), median(baselineMillis),
          medianLong(mvvLvaNodes), median(mvvLvaMillis));
    }
    out.printf("benchmark_status=%s%n", passed ? "passed" : "failed");
  }

  private static Measurement measure(SearchPositionSuite.Position position, int depth,
      boolean mvvLvaEnabled) {
    Board board = Fen.parse(position.fen());
    AlphaBetaSearch search = new AlphaBetaSearch(true, true, true, mvvLvaEnabled);
    long start = System.nanoTime();
    SearchResult result = search.findBestMove(board, new SearchLimits(depth));
    return new Measurement(result, (System.nanoTime() - start) / 1_000_000.0);
  }

  private static SearchResult search(SearchPositionSuite.Position position, int depth,
      boolean mvvLvaEnabled) {
    Board board = Fen.parse(position.fen());
    return new AlphaBetaSearch(true, true, true, mvvLvaEnabled)
        .findBestMove(board, new SearchLimits(depth));
  }

  private static String format(Move move) {
    return MoveNotation.format(move);
  }

  private static double median(List<Double> values) {
    return SearchBenchmark.median(values.stream().mapToDouble(Double::doubleValue).toArray());
  }

  private static double medianLong(List<Long> values) {
    return SearchBenchmark.median(values.stream().mapToDouble(Long::doubleValue).toArray());
  }

  record Config(int depth, int warmups, int samples) {

    Config {
      if (depth < 1 || warmups < 0 || samples < 1) {
        throw new IllegalArgumentException("Invalid benchmark configuration");
      }
    }

    static Config fromArgs(String[] args) {
      if (args.length == 0) {
        return new Config(3, 2, 5);
      }
      if (args.length != 3) {
        throw new IllegalArgumentException("Expected: depth warmups samples");
      }
      return new Config(Integer.parseInt(args[0]), Integer.parseInt(args[1]),
          Integer.parseInt(args[2]));
    }
  }

  private record Measurement(SearchResult result, double millis) {
  }
}
