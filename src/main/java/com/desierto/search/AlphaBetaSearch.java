package com.desierto.search;

import com.desierto.domain.Board;
import com.desierto.domain.Color;
import com.desierto.domain.DrawDetector;
import com.desierto.domain.LegalMove;
import com.desierto.domain.Move;
import com.desierto.domain.MoveGenerator;
import com.desierto.domain.MoveNotation;
import com.desierto.domain.SearchPosition;
import com.desierto.search.evaluation.PositionEvaluator;
import com.desierto.search.evaluation.StandardPositionEvaluator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class AlphaBetaSearch implements SearchAlgorithm {

  private final PositionEvaluator evaluator;
  private final MoveGenerator moveGenerator;
  private final MoveOrderingStrategy moveOrderingStrategy;
  private final QuiescenceSearch quiescenceSearch;
  private final boolean transpositionsEnabled;
  private final boolean transpositionMoveOrderingEnabled;

  public AlphaBetaSearch() {
    this(true);
  }

  public AlphaBetaSearch(boolean quiescenceEnabled) {
    this(quiescenceEnabled, true);
  }

  public AlphaBetaSearch(boolean quiescenceEnabled, boolean transpositionsEnabled) {
    this(quiescenceEnabled, transpositionsEnabled, true);
  }

  public AlphaBetaSearch(boolean quiescenceEnabled, boolean transpositionsEnabled,
      boolean transpositionMoveOrderingEnabled) {
    this(quiescenceEnabled, transpositionsEnabled, transpositionMoveOrderingEnabled, true);
  }

  public AlphaBetaSearch(boolean quiescenceEnabled, boolean transpositionsEnabled,
      boolean transpositionMoveOrderingEnabled, boolean mvvLvaEnabled) {
    this(new StandardPositionEvaluator(), new MoveGenerator(),
        new TacticalMoveOrderingStrategy(mvvLvaEnabled), quiescenceEnabled,
        transpositionsEnabled, transpositionMoveOrderingEnabled);
  }

  AlphaBetaSearch(PositionEvaluator evaluator, MoveGenerator moveGenerator) {
    this(evaluator, moveGenerator, new TacticalMoveOrderingStrategy());
  }

  AlphaBetaSearch(PositionEvaluator evaluator, MoveGenerator moveGenerator,
      MoveOrderingStrategy moveOrderingStrategy) {
    this(evaluator, moveGenerator, moveOrderingStrategy, true);
  }

  AlphaBetaSearch(PositionEvaluator evaluator, MoveGenerator moveGenerator,
      MoveOrderingStrategy moveOrderingStrategy, boolean quiescenceEnabled) {
    this(evaluator, moveGenerator, moveOrderingStrategy, quiescenceEnabled, false);
  }

  AlphaBetaSearch(PositionEvaluator evaluator, MoveGenerator moveGenerator,
      MoveOrderingStrategy moveOrderingStrategy, boolean quiescenceEnabled,
      boolean transpositionsEnabled) {
    this(evaluator, moveGenerator, moveOrderingStrategy, quiescenceEnabled, transpositionsEnabled,
        true);
  }

  AlphaBetaSearch(PositionEvaluator evaluator, MoveGenerator moveGenerator,
      MoveOrderingStrategy moveOrderingStrategy, boolean quiescenceEnabled,
      boolean transpositionsEnabled, boolean transpositionMoveOrderingEnabled) {
    this.evaluator = Objects.requireNonNull(evaluator, "evaluator must not be null");
    this.moveGenerator = Objects.requireNonNull(moveGenerator, "moveGenerator must not be null");
    this.moveOrderingStrategy = Objects.requireNonNull(moveOrderingStrategy,
        "moveOrderingStrategy must not be null");
    this.quiescenceSearch = quiescenceEnabled
        ? new QuiescenceSearch(evaluator, moveGenerator, moveOrderingStrategy) : null;
    this.transpositionsEnabled = transpositionsEnabled;
    this.transpositionMoveOrderingEnabled = transpositionMoveOrderingEnabled;
  }

  @Override
  public SearchResult findBestMove(Board board, SearchLimits limits) {
    return findBestMove(board, limits, Optional.empty());
  }

  public SearchResult findBestMove(Board board, SearchLimits limits,
      Optional<MoveKey> preferredMove) {
    return findBestMove(board, limits, preferredMove, new SearchContext());
  }

  SearchResult findBestMove(Board board, SearchLimits limits, Optional<MoveKey> preferredMove,
      SearchContext context) {
    Objects.requireNonNull(board, "board must not be null");
    Objects.requireNonNull(limits, "limits must not be null");
    Objects.requireNonNull(preferredMove, "preferredMove must not be null");
    Objects.requireNonNull(context, "context must not be null");
    if (transpositionsEnabled) {
      context.enableTranspositions();
    }
    context.setTranspositionMoveOrderingEnabled(transpositionMoveOrderingEnabled);

    SearchPosition position = new SearchPosition(board);
    Board workingBoard = position.board();
    Color perspective = workingBoard.getSideToMove();
    context.visitPosition();
    List<LegalMove> legalMoves = moveGenerator.generateLegalMoveApplications(workingBoard,
        perspective);
    context.checkTime();
    if (legalMoves.isEmpty()) {
      int score = evaluator.evaluate(workingBoard, perspective, 0);
      context.checkTime();
      return new SearchResult(Optional.empty(), perspective, score, 0, context.nodes(),
          Optional.empty(), SearchTrace.EMPTY, false, Optional.empty(), context.statistics());
    }
    if (isAutomaticDraw(workingBoard)) {
      context.checkTime();
      return new SearchResult(Optional.empty(), perspective, 0, 0, context.nodes(),
          Optional.empty(), SearchTrace.EMPTY, false, Optional.empty(), context.statistics());
    }

    return searchRootMoves(position, legalMoves, limits.maxDepth(), perspective, preferredMove,
        context);
  }

  private SearchResult searchRootMoves(SearchPosition position, List<LegalMove> legalMoves,
      int depth,
      Color perspective, Optional<MoveKey> preferredMove, SearchContext context) {
    Board workingBoard = position.board();
    Optional<DrawClaim> claim = SearchDrawRules.claim(workingBoard, legalMoves);
    Move bestMove = null;
    int bestScore = claim.isPresent() ? 0 : Integer.MIN_VALUE;
    int alpha = bestScore;
    int beta = Integer.MAX_VALUE;
    List<SearchTrace.Alternative> alternatives = new ArrayList<>();
    List<String> bestLine = List.of();
    List<LegalMove> orderedMoves = moveOrderingStrategy.order(workingBoard, legalMoves,
        preferredMove);
    context.checkTime();
    for (LegalMove legalMove : orderedMoves) {
      Move move = legalMove.move();
      int score;
      int initialAlpha = alpha;
      try (SearchPosition.MoveScope ignored = position.exploreMove(legalMove)) {
        score = alphaBeta(position, depth - 1, perspective, 1, alpha, beta, context);
      }
      String notation = MoveNotation.format(move);
      alternatives.add(new SearchTrace.Alternative(notation, score,
          score <= initialAlpha ? SearchTrace.Bound.UPPER : SearchTrace.Bound.EXACT));
      if (score > bestScore) {
        bestScore = score;
        bestMove = move;
        bestLine = new ArrayList<>();
        bestLine.add(notation);
        bestLine.addAll(context.pvLine(1));
      }
      alpha = Math.max(alpha, bestScore);
    }
    context.checkTime();
    alternatives.sort(Comparator.comparingInt(SearchTrace.Alternative::score).reversed());
    List<SearchTrace.Alternative> topAlternatives = List.copyOf(
        alternatives.subList(0, Math.min(3, alternatives.size())));
    if (bestMove == null && claim.isPresent()) {
      Optional<Move> intended = claim.orElseThrow().intendedMove().map(position::originalMove);
      return new SearchResult(Optional.empty(), perspective, 0, depth, context.nodes(),
          Optional.of(new DrawClaim(intended)), new SearchTrace(List.of(), topAlternatives), false,
          Optional.empty(), context.statistics());
    }
    return new SearchResult(Optional.of(position.originalMove(bestMove)), perspective, bestScore,
        depth,
        context.nodes(), Optional.empty(), new SearchTrace(bestLine, topAlternatives), false,
        Optional.empty(), context.statistics());
  }

  private int alphaBeta(SearchPosition position, int remainingDepth, Color perspective,
      int plyFromRoot, int alpha,
      int beta, SearchContext context) {
    List<String> principalVariation = context.pvLine(plyFromRoot);
    principalVariation.clear();
    Board board = position.board();
    if (remainingDepth == 0 && quiescenceSearch != null) {
      return quiescenceSearch.search(position, perspective, plyFromRoot, alpha, beta, context);
    }
    context.visitPosition();
    if (isAutomaticDraw(board)) {
      context.checkTime();
      return 0;
    }
    if (remainingDepth == 0) {
      return evaluateLeaf(board, perspective, plyFromRoot, context);
    }

    int originalAlpha = alpha;
    int originalBeta = beta;
    long key = 0;
    TranspositionTable.Entry entry = null;
    if (context.table != null) {
      key = PositionHash.of(board);
      context.transpositionProbes++;
      entry = context.table.find(key);
      if (entry != null) {
        context.transpositionHits++;
        if (entry.depth() == remainingDepth && entry.ply() == plyFromRoot) {
          context.transpositionScoreHits++;
          if (entry.canCutOff(alpha, beta)) {
            context.transpositionCutoffs++;
            return entry.score();
          }
        }
      }
    }

    List<LegalMove> legalMoves = moveGenerator.generateLegalMoveApplications(board,
        board.getSideToMove());
    context.checkTime();
    if (legalMoves.isEmpty()) {
      int score = evaluator.evaluate(board, perspective, plyFromRoot);
      context.checkTime();
      if (context.table != null) {
        context.transpositionStores++;
        context.table.store(key, remainingDepth, plyFromRoot, score, originalAlpha, originalBeta,
            null);
      }
      return score;
    }

    Optional<MoveKey> transpositionMove = !context.transpositionMoveOrderingEnabled
        || entry == null || entry.bestMove() == null
        ? Optional.empty()
        : legalMoves.stream().map(LegalMove::move).map(MoveKey::from)
            .filter(entry.bestMove()::equals).findFirst();
    if (transpositionMove.isPresent()) {
      context.transpositionMoveUses++;
    }

    NodeResult nodeResult;
    if (board.getSideToMove() == perspective) {
      nodeResult = maximizeScore(position, legalMoves, remainingDepth, perspective, plyFromRoot,
          alpha, beta, transpositionMove, context);
    } else {
      nodeResult = minimizeScore(position, legalMoves, remainingDepth, perspective, plyFromRoot,
          alpha, beta, transpositionMove, context);
    }
    if (context.table != null) {
      context.transpositionStores++;
      context.table.store(key, remainingDepth, plyFromRoot, nodeResult.score(), originalAlpha,
          originalBeta, transpositionMoveOrderingEnabled ? nodeResult.bestMove() : null);
    }
    return nodeResult.score();
  }

  private NodeResult maximizeScore(SearchPosition position, List<LegalMove> legalMoves,
      int remainingDepth, Color perspective, int plyFromRoot, int alpha, int beta,
      Optional<MoveKey> transpositionMove, SearchContext context) {
    Board board = position.board();
    int bestScore = SearchDrawRules.claim(board, legalMoves).isPresent() ? 0 : Integer.MIN_VALUE;
    MoveKey bestMove = null;
    alpha = Math.max(alpha, bestScore);
    int moveIndex = 0;
    for (LegalMove legalMove : orderMoves(board, legalMoves, transpositionMove, context)) {
      int score;
      try (SearchPosition.MoveScope ignored = position.exploreMove(legalMove)) {
        score = alphaBeta(position, remainingDepth - 1, perspective, plyFromRoot + 1, alpha, beta,
            context);
      }
      if (score > bestScore) {
        bestMove = MoveKey.from(legalMove.move());
        updatePrincipalVariation(context, plyFromRoot, legalMove.move());
      }
      bestScore = Math.max(bestScore, score);
      alpha = Math.max(alpha, bestScore);
      if (alpha >= beta) {
        context.betaCutoffs++;
        if (moveIndex == 0) {
          context.firstMoveCutoffs++;
        }
        break;
      }
      moveIndex++;
    }
    return new NodeResult(bestScore, bestMove);
  }

  private NodeResult minimizeScore(SearchPosition position, List<LegalMove> legalMoves,
      int remainingDepth, Color perspective, int plyFromRoot, int alpha, int beta,
      Optional<MoveKey> transpositionMove, SearchContext context) {
    Board board = position.board();
    int bestScore = SearchDrawRules.claim(board, legalMoves).isPresent() ? 0 : Integer.MAX_VALUE;
    MoveKey bestMove = null;
    beta = Math.min(beta, bestScore);
    int moveIndex = 0;
    for (LegalMove legalMove : orderMoves(board, legalMoves, transpositionMove, context)) {
      int score;
      try (SearchPosition.MoveScope ignored = position.exploreMove(legalMove)) {
        score = alphaBeta(position, remainingDepth - 1, perspective, plyFromRoot + 1, alpha, beta,
            context);
      }
      if (score < bestScore) {
        bestMove = MoveKey.from(legalMove.move());
        updatePrincipalVariation(context, plyFromRoot, legalMove.move());
      }
      bestScore = Math.min(bestScore, score);
      beta = Math.min(beta, bestScore);
      if (alpha >= beta) {
        context.betaCutoffs++;
        if (moveIndex == 0) {
          context.firstMoveCutoffs++;
        }
        break;
      }
      moveIndex++;
    }
    return new NodeResult(bestScore, bestMove);
  }

  private boolean isAutomaticDraw(Board board) {
    return DrawDetector.isDeadByInsufficientMaterial(board)
        || DrawDetector.isSeventyFiveMoveDraw(board, moveGenerator)
        || DrawDetector.isThreefoldRepetitionDraw(board, moveGenerator);
  }

  private int evaluateLeaf(Board board, Color perspective, int plyFromRoot, SearchContext context) {
    int score = evaluator.evaluate(board, perspective, plyFromRoot);
    if (SearchDrawRules.canClaim(board, moveGenerator)) {
      score = SearchDrawRules.withClaimOption(score, board, perspective);
    }
    context.checkTime();
    return score;
  }

  private static void updatePrincipalVariation(SearchContext context, int plyFromRoot, Move move) {
    List<String> principalVariation = context.pvLine(plyFromRoot);
    principalVariation.clear();
    principalVariation.add(MoveNotation.format(move));
    principalVariation.addAll(context.pvLine(plyFromRoot + 1));
  }

  private List<LegalMove> orderMoves(Board board, List<LegalMove> legalMoves,
      Optional<MoveKey> preferredMove, SearchContext context) {
    List<LegalMove> orderedMoves = moveOrderingStrategy.order(board, legalMoves, preferredMove);
    if (preferredMove.isPresent() && !orderedMoves.isEmpty()
        && !MoveKey.from(orderedMoves.getFirst().move()).equals(preferredMove.orElseThrow())) {
      ArrayList<LegalMove> prioritizedMoves = new ArrayList<>(orderedMoves);
      for (int i = 1; i < prioritizedMoves.size(); i++) {
        if (MoveKey.from(prioritizedMoves.get(i).move()).equals(preferredMove.orElseThrow())) {
          prioritizedMoves.add(0, prioritizedMoves.remove(i));
          orderedMoves = List.copyOf(prioritizedMoves);
          break;
        }
      }
    }
    context.checkTime();
    return orderedMoves;
  }

  private record NodeResult(int score, MoveKey bestMove) {

  }

  static final class SearchContext {

    private long nodes;
    private final BooleanSupplier timeExpired;
    private final List<List<String>> pvLines = new ArrayList<>();
    private TranspositionTable table;
    private long quiescenceNodes;
    private long transpositionProbes;
    private long transpositionHits;
    private long transpositionScoreHits;
    private long transpositionCutoffs;
    private long transpositionMoveUses;
    private long transpositionStores;
    private long betaCutoffs;
    private long firstMoveCutoffs;
    private boolean transpositionMoveOrderingEnabled;

    SearchContext() {
      this(() -> false);
    }

    SearchContext(BooleanSupplier timeExpired) {
      this.timeExpired = Objects.requireNonNull(timeExpired, "timeExpired must not be null");
    }

    void checkTime() {
      if (timeExpired.getAsBoolean()) {
        throw new SearchDeadlineExceeded();
      }
    }

    void enableTranspositions() {
      if (table == null) {
        table = new TranspositionTable(TranspositionTable.DEFAULT_CAPACITY);
      }
    }

    void setTranspositionMoveOrderingEnabled(boolean enabled) {
      transpositionMoveOrderingEnabled = enabled;
    }

    void visitPosition() {
      checkTime();
      nodes++;
    }

    void visitQuiescencePosition() {
      visitPosition();
      quiescenceNodes++;
    }

    long nodes() {
      return nodes;
    }

    SearchStatistics statistics() {
      return new SearchStatistics(quiescenceNodes, transpositionProbes, transpositionHits,
          transpositionScoreHits, transpositionCutoffs, transpositionMoveUses,
          transpositionStores, betaCutoffs, firstMoveCutoffs);
    }

    List<String> pvLine(int ply) {
      while (pvLines.size() <= ply) {
        pvLines.add(new ArrayList<>());
      }
      return pvLines.get(ply);
    }
  }

  static final class SearchDeadlineExceeded extends RuntimeException {

    SearchDeadlineExceeded() {
      super(null, null, false, false);
    }
  }
}
