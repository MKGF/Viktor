package com.desierto.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.desierto.domain.Board;
import com.desierto.domain.BoardFactory;
import com.desierto.domain.Cell;
import com.desierto.domain.Color;
import com.desierto.domain.LegalMove;
import com.desierto.domain.Move;
import com.desierto.domain.MoveGenerator;
import com.desierto.domain.MoveType;
import com.desierto.domain.pieces.Bishop;
import com.desierto.domain.pieces.King;
import com.desierto.domain.pieces.Knight;
import com.desierto.domain.pieces.Pawn;
import com.desierto.domain.pieces.Queen;
import com.desierto.domain.pieces.Rook;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TacticalMoveOrderingStrategyTest {

  private final MoveGenerator moveGenerator = new MoveGenerator();
  private final TacticalMoveOrderingStrategy strategy = new TacticalMoveOrderingStrategy();

  @Test
  void shouldOrderPromotionsCapturesChecksAndQuietMoves() {
    Board board = orderingPosition();
    List<LegalMove> legalMoves = moveGenerator.generateLegalMoveApplications(board, Color.WHITE);
    Move promotion = findMove(legalMoves, Cell.E7, Cell.E8, MoveType.PROMOTION);
    Move capture = findMove(legalMoves, Cell.A1, Cell.A4, MoveType.CAPTURE);
    Move check = findMove(legalMoves, Cell.D1, Cell.D8, MoveType.NORMAL);
    Move quietMove = findMove(legalMoves, Cell.D1, Cell.D2, MoveType.NORMAL);

    List<LegalMove> orderedMoves = strategy.order(board, legalMoves, Optional.empty());

    assertTrue(indexOf(orderedMoves, promotion) < indexOf(orderedMoves, capture));
    assertTrue(indexOf(orderedMoves, capture) < indexOf(orderedMoves, check));
    assertTrue(indexOf(orderedMoves, check) < indexOf(orderedMoves, quietMove));
  }

  @Test
  void shouldPutThePreferredMoveBeforeTacticalMoves() {
    Board board = orderingPosition();
    List<LegalMove> legalMoves = moveGenerator.generateLegalMoveApplications(board, Color.WHITE);
    Move quietMove = findMove(legalMoves, Cell.D1, Cell.D2, MoveType.NORMAL);

    List<LegalMove> orderedMoves = strategy.order(board, legalMoves, Optional.of(MoveKey.from(quietMove)));

    assertEquals(MoveKey.from(quietMove), MoveKey.from(orderedMoves.getFirst().move()));
  }

  @Test
  void shouldOrderCapturesUsingMostValuableVictimAndLeastValuableAttacker() {
    Board board = captureOrderingPosition();
    List<LegalMove> legalMoves = moveGenerator.generateLegalMoveApplications(board, Color.WHITE);
    Move pawnTakesQueen = findMove(legalMoves, Cell.E4, Cell.D5, MoveType.CAPTURE);
    Move knightTakesQueen = findMove(legalMoves, Cell.C3, Cell.D5, MoveType.CAPTURE);
    Move pawnTakesPawn = findMove(legalMoves, Cell.E4, Cell.F5, MoveType.CAPTURE);

    List<LegalMove> orderedMoves = new TacticalMoveOrderingStrategy(true)
        .order(board, legalMoves, Optional.empty());

    assertTrue(indexOf(orderedMoves, pawnTakesQueen) < indexOf(orderedMoves, knightTakesQueen));
    assertTrue(indexOf(orderedMoves, knightTakesQueen) < indexOf(orderedMoves, pawnTakesPawn));
  }

  @Test
  void shouldPrioritizeVictimValueBeforeAttackerValueByDefault() {
    Board board = BoardFactory.position()
        .castlingRights(false, false, false, false)
        .place(new King(Color.WHITE, Cell.H1), Cell.H1)
        .place(new Queen(Color.WHITE, Cell.A1), Cell.A1)
        .place(new Pawn(Color.WHITE, Cell.E4), Cell.E4)
        .place(new Bishop(Color.BLACK, Cell.A5), Cell.A5)
        .place(new Knight(Color.BLACK, Cell.F5), Cell.F5)
        .place(new King(Color.BLACK, Cell.H8), Cell.H8)
        .build();
    List<LegalMove> moves = moveGenerator.generateLegalMoveApplications(board, Color.WHITE);
    Move queenTakesBishop = findMove(moves, Cell.A1, Cell.A5, MoveType.CAPTURE);
    Move pawnTakesKnight = findMove(moves, Cell.E4, Cell.F5, MoveType.CAPTURE);
    List<LegalMove> input = List.of(
        moves.stream().filter(move -> move.move().equals(pawnTakesKnight)).findFirst().orElseThrow(),
        moves.stream().filter(move -> move.move().equals(queenTakesBishop)).findFirst().orElseThrow());

    assertEquals(queenTakesBishop, strategy.order(board, input, Optional.empty()).getFirst().move());
    assertEquals(pawnTakesKnight,
        new TacticalMoveOrderingStrategy(false).order(board, input, Optional.empty())
            .getFirst().move());
    assertEquals(pawnTakesKnight,
        strategy.order(board, input, Optional.of(MoveKey.from(pawnTakesKnight)))
            .getFirst().move());
  }

  private Board orderingPosition() {
    return BoardFactory.position()
        .castlingRights(false, false, false, false)
        .place(new King(Color.WHITE, Cell.E1), Cell.E1)
        .place(new Rook(Color.WHITE, Cell.A1), Cell.A1)
        .place(new Queen(Color.WHITE, Cell.D1), Cell.D1)
        .place(new Pawn(Color.WHITE, Cell.E7), Cell.E7)
        .place(new Pawn(Color.BLACK, Cell.A4), Cell.A4)
        .place(new King(Color.BLACK, Cell.H8), Cell.H8)
        .build();
  }

  private Board captureOrderingPosition() {
    return BoardFactory.position()
        .castlingRights(false, false, false, false)
        .place(new King(Color.WHITE, Cell.E1), Cell.E1)
        .place(new Rook(Color.WHITE, Cell.A1), Cell.A1)
        .place(new Pawn(Color.WHITE, Cell.E4), Cell.E4)
        .place(new Knight(Color.WHITE, Cell.C3), Cell.C3)
        .place(new Pawn(Color.BLACK, Cell.A4), Cell.A4)
        .place(new Queen(Color.BLACK, Cell.D5), Cell.D5)
        .place(new Pawn(Color.BLACK, Cell.F5), Cell.F5)
        .place(new King(Color.BLACK, Cell.H8), Cell.H8)
        .build();
  }

  private Move findMove(List<LegalMove> moves, Cell from, Cell to, MoveType type) {
    return moves.stream()
        .map(LegalMove::move)
        .filter(move -> move.from().equals(from) && move.to().equals(to) && move.type() == type)
        .findFirst()
        .orElseThrow();
  }

  private int indexOf(List<LegalMove> moves, Move move) {
    return moves.stream().map(LegalMove::move).toList().indexOf(move);
  }
}
