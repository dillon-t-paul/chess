package client;

import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;

import java.util.Locale;

public final class ChessInputParser {
    private ChessInputParser() {
    }

    public static ChessPosition parsePosition(String square) {
        if (square == null || !square.matches("(?i)[a-h][1-8]")) {
            throw new IllegalArgumentException("Invalid chess square");
        }

        int column = Character.toLowerCase(square.charAt(0)) - 'a' + 1;
        int row = square.charAt(1) - '0';

        return new ChessPosition(row, column);
    }

    public static ChessMove parseMove(String from, String to, String promotion) {
        ChessPiece.PieceType promotionType = null;

        if (promotion != null) {
            promotionType = ChessPiece.PieceType.valueOf(
                    promotion.toUpperCase(Locale.ROOT)
            );

            if (promotionType != ChessPiece.PieceType.QUEEN
                    && promotionType != ChessPiece.PieceType.ROOK
                    && promotionType != ChessPiece.PieceType.BISHOP
                    && promotionType != ChessPiece.PieceType.KNIGHT) {
                throw new IllegalArgumentException("Invalid promotion piece");
            }
        }

        return new ChessMove(
                parsePosition(from),
                parsePosition(to),
                promotionType
        );
    }
}