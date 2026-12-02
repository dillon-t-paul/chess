package client;

import chess.ChessPosition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClientMainTests {
    @Test
    void parsePositionConvertsBoardSquares() {
        assertEquals(new ChessPosition(2,5), ClientMain.parsePosition("e2"));
        assertEquals(new ChessPosition(8,8), ClientMain.parsePosition("H8"));
        assertEquals(new ChessPosition(1,1), ClientMain.parsePosition("a1"));
    }

    @Test
    void parsePositionRejectsInvalidSquares() {
        assertThrows(IllegalArgumentException.class, () -> ClientMain.parsePosition("i2"));
        assertThrows(IllegalArgumentException.class, () -> ClientMain.parsePosition("e9"));
        assertThrows(IllegalArgumentException.class, () -> ClientMain.parsePosition("ee"));
        assertThrows(IllegalArgumentException.class, () -> ClientMain.parsePosition("null"));
        assertThrows(IllegalArgumentException.class, () -> ClientMain.parsePosition("e0"));
        assertThrows(IllegalArgumentException.class, () -> ClientMain.parsePosition("99"));
    }
}
