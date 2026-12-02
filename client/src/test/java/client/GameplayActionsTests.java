package client;

import chess.ChessPosition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GameplayActionsTests {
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
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("null"));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("e0"));
        assertThrows(IllegalArgumentException.class, () -> ChessInputParser.parsePosition("99"));
    }
}
