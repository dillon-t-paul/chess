package client;

import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChessInputParserTests {
    @Test
    void parsePositionConvertsBoardSquares() {
        assertEquals(new ChessPosition(2,5), ChessInputParser.parsePosition("e2"));
        assertEquals(new ChessPosition(8,8), ChessInputParser.parsePosition("H8"));
        assertEquals(new ChessPosition(1,1), ChessInputParser.parsePosition("a1"));
    }

    @Test
    void parsePositionRejectsInvalidSquares() {
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("i2"));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("e9"));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("ee"));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition(null));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("e0"));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("99"));
    }

    @Test
    void parseMoveWithoutPromotion() {
        ChessMove expected = new ChessMove(new ChessPosition(2,5), new ChessPosition(4,5), null);
        assertEquals(expected, ChessInputParser.parseMove("e2", "e4", null));
    }

    @Test
    void parseMoveWithPromotion() {
        ChessMove expected = new ChessMove(new ChessPosition(7,1), new ChessPosition(8,1), ChessPiece.PieceType.QUEEN);
        assertEquals(expected, ChessInputParser.parseMove("a7", "a8", "queen"));
    }

    @Test
    void parseMoveRejectNonPromotionPiece() {
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parseMove("a7", "a8", "king"));
    }

    @Test
    void parseMoveRejectsUnknownPromotionName() {
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parseMove("a7", "a8", "wanton"));

    }
}
