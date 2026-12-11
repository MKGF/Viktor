package com.desierto.search;

import com.desierto.domain.Board;
import com.desierto.domain.LegalMove;
import com.desierto.domain.Move;
import com.desierto.domain.Piece;
import com.desierto.domain.pieces.Bishop;
import com.desierto.domain.pieces.King;
import com.desierto.domain.pieces.Knight;
import com.desierto.domain.pieces.Pawn;
import com.desierto.domain.pieces.Queen;
import com.desierto.domain.pieces.Rook;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class TacticalMoveOrderingStrategy implements MoveOrderingStrategy {

  private final boolean mvvLvaEnabled;

  public TacticalMoveOrderingStrategy() {
    this(true);
  }

  public TacticalMoveOrderingStrategy(boolean mvvLvaEnabled) {
    this.mvvLvaEnabled = mvvLvaEnabled;
  }

  @Override
  public List<LegalMove> order(Board board, List<LegalMove> legalMoves,
      Optional<MoveKey> preferredMove) {
    Objects.requireNonNull(board, "board must not be null");
    Objects.requireNonNull(legalMoves, "legalMoves must not be null");
    Objects.requireNonNull(preferredMove, "preferredMove must not be null");

    List<LegalMove> principalVariationMoves = new ArrayList<>();
    List<LegalMove> promotions = new ArrayList<>();
    List<LegalMove> captures = new ArrayList<>();
    List<LegalMove> checks = new ArrayList<>();
    List<LegalMove> quietMoves = new ArrayList<>();
    for (LegalMove legalMove : legalMoves) {
      Move move = legalMove.move();
      if (preferredMove.filter(key -> key.equals(MoveKey.from(move))).isPresent()) {
        principalVariationMoves.add(legalMove);
      } else if (move.isPromotion()) {
        promotions.add(legalMove);
      } else if (move.isCapture()) {
        captures.add(legalMove);
      } else if (givesCheck(legalMove)) {
        checks.add(legalMove);
      } else {
        quietMoves.add(legalMove);
      }
    }

    if (mvvLvaEnabled) {
      captures.sort(Comparator.<LegalMove>comparingInt(
              move -> pieceValue(move.move().capturedPiece())).reversed()
          .thenComparingInt(move -> pieceValue(move.move().piece())));
    }

    List<LegalMove> orderedMoves = new ArrayList<>(legalMoves.size());
    orderedMoves.addAll(principalVariationMoves);
    orderedMoves.addAll(promotions);
    orderedMoves.addAll(captures);
    orderedMoves.addAll(checks);
    orderedMoves.addAll(quietMoves);
    return List.copyOf(orderedMoves);
  }

  private int pieceValue(Piece piece) {
    if (piece instanceof Pawn) {
      return 100;
    }
    if (piece instanceof Knight) {
      return 320;
    }
    if (piece instanceof Bishop) {
      return 330;
    }
    if (piece instanceof Rook) {
      return 500;
    }
    if (piece instanceof Queen) {
      return 900;
    }
    if (piece instanceof King) {
      return 20_000;
    }
    throw new IllegalArgumentException("Unknown piece type");
  }

  private boolean givesCheck(LegalMove legalMove) {
    return legalMove.givesCheck();
  }
}
