package com.desierto.benchmark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class SearchComparisonBenchmarkTest {

  @Test
  void shouldCompareBaselineAndExperimentalSearchOnThePositionSuite() {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
      SearchPositionSuite.run(2, output);
    }

    String report = bytes.toString(StandardCharsets.UTF_8);
    assertTrue(report.contains("suite=search-v1 baseline=1.3.0 experimental=1.4.0 depth=2"));
    for (String category : new String[]{"tactical", "defensive", "strategic", "endgame"}) {
      assertTrue(report.contains("category=" + category));
      assertTrue(report.contains("baseline_accepted=true"));
      assertTrue(report.contains("experimental_accepted=true"));
      assertTrue(report.contains("scores_equal=true"));
    }
    assertTrue(report.contains("suite_status=passed"));
  }

  @Test
  void shouldRunPairedGamesWithColorsInvertedAndValidateConfiguration() {
    assertEquals(new SearchMatchBenchmark.Config(2, 3, 80),
        SearchMatchBenchmark.Config.fromArgs(new String[0]));
    assertThrows(IllegalArgumentException.class,
        () -> SearchMatchBenchmark.Config.fromArgs(new String[]{"1"}));
    assertThrows(IllegalArgumentException.class,
        () -> new SearchMatchBenchmark.Config(0, 1, 8));
    assertThrows(IllegalArgumentException.class,
        () -> new SearchMatchBenchmark.Config(1, 1, 3));

    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    SearchMatchBenchmark.Summary summary;
    try (PrintStream output = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
      summary = SearchMatchBenchmark.run(new SearchMatchBenchmark.Config(1, 1, 8), output);
    }

    String report = bytes.toString(StandardCharsets.UTF_8);
    assertEquals(2, summary.games());
    assertEquals(2, summary.draws());
    assertEquals(0.5, summary.baselineScoreRate());
    assertTrue(report.contains("baseline_color=white"));
    assertTrue(report.contains("baseline_color=black"));
    assertTrue(report.contains("opening=e2e4 e7e5 g1f3 b8c6"));
    assertTrue(report.contains("summary games=2 baseline_wins=0 draws=2 baseline_losses=0"));
  }
}
