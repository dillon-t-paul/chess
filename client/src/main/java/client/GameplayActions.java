package client;

import chess.*;
import client.websocket.ServerMessageObserver;
import client.websocket.WebSocketCommunicator;
import datamodels.AuthData;
import datamodels.GameData;
import ui.BoardPrinter;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.util.*;
import java.util.function.BiFunction;

public class GameplayActions implements ServerMessageObserver {
    private final int serverPort;
    private final Scanner scanner;
    private final Runnable printPrompt;
    private final Runnable returnToLobby;
    private final Runnable quitClient;
    private final BiFunction<Integer, ServerMessageObserver, WebSocketCommunicator> communicatorFactory;
    private String authToken;

    private volatile GameData activeGame;
    private volatile ChessGame.TeamColor playerColor;
    private WebSocketCommunicator webSocketCommunicator;

    public GameplayActions(int serverPort, Scanner scanner, Runnable printPrompt, Runnable returnToLobby,
                           Runnable quitClient, BiFunction<Integer, ServerMessageObserver, WebSocketCommunicator> communicatorFactory) {
        this.serverPort = serverPort;
        this.scanner = scanner;
        this.printPrompt = printPrompt;
        this.returnToLobby = returnToLobby;
        this.quitClient = quitClient;
        this.communicatorFactory = communicatorFactory;
    }

    public void startGame(AuthData authData, GameData game, ChessGame.TeamColor color) {
        this.authToken = authData.authToken();
        this.activeGame = game;
        this.playerColor = color;

        WebSocketCommunicator connection = communicatorFactory.apply(serverPort, this);
        this.webSocketCommunicator = connection;
        connection.connect(this.authToken, game.gameID()).whenComplete((ignored, error) -> {
            if (error!=null) {
                System.out.println("Could not connect to the game: " + error.getMessage());
                clearGame();
                returnToLobby.run();
            }
        });
    }

    public void runGameplay() {
        printPrompt.run();
        if (!scanner.hasNextLine()) {
            leaveGame();
            quitClient.run();
            return;
        }
        String input = scanner.nextLine().trim();
        if (input.isEmpty()) {
            return;
        }
        String[] arguments = input.split("\\s+");
        String command = arguments[0].toLowerCase(Locale.ROOT);

        switch (command) {
            case "help" -> printGameplayHelp();
            case "board", "redraw" -> redrawBoard();
            case "move" -> makeMove(arguments);
            case "highlight" -> highlightMoves(arguments);
            case "resign" -> resign(arguments);
            case "leave" -> leaveGame();
            case "quit" -> {
                leaveGame();
                quitClient.run();
            }
            default -> System.out.println("Unknown command. Type help to see available commands.");
        }
    }

    private void printGameplayHelp() {
        System.out.println("board - display the current board");
        System.out.println("move <FROM> <TO> [PROMOTION] - make a move, for example move e2 e4");
        System.out.println("highlight <SQUARE> - show a piece and its legal moves");
        System.out.println("resign - forfeit the game");
        System.out.println("leave - leave the game and return to the menu");
        System.out.println("help - show these commands");
        System.out.println("quit - leave the game and exit");
    }

    private void redrawBoard() {
        if (activeGame==null || activeGame.game()==null) {
            System.out.println("There is no game board");
            return;
        }
        BoardPrinter.drawBoard(activeGame.game(), boardPerspective(), null);
    }

    private void makeMove(String[] arguments) {
        if (arguments.length<3 || arguments.length>4) {
            System.out.println("Usage: move <FROM> <TO> [PROMOTION]");
            return;
        }
        try {
            String promotion;
            if (arguments.length==4) {
                promotion = arguments[3];
            } else {
                promotion = null;
            }

            ChessMove move = ChessInputParser.parseMove(arguments[1], arguments[2], promotion);
            sendCommand(UserGameCommand.CommandType.MAKE_MOVE, move);
        } catch (IllegalArgumentException exception) {
            System.out.println("Use squares like e2 and e4.");
            System.out.println("Promotion must be QUEEN, ROOK, BISHOP, or KNIGHT.");
        }
    }

    private void highlightMoves(String[] arguments) {
        if (arguments.length !=2) {
            System.out.println("Usage: highlight <SQUARE>");
            return;
        }
        if (activeGame==null || activeGame.game()==null) {
            System.out.println("There is no game board.");
            return;
        }

        try {
            ChessPosition selected = ChessInputParser.parsePosition(arguments[1]);
            ChessPiece piece = activeGame.game().getBoard().getPiece(selected);
            if (piece ==null) {
                System.out.println("That square is empty.");
                return;
            }

            Set<ChessPosition> highlightedSquares = new HashSet<>();
            highlightedSquares.add(selected);
            Collection<ChessMove> legalMoves = activeGame.game().validMoves(selected);
            if (legalMoves!=null) {
                for (ChessMove move : legalMoves) {
                    highlightedSquares.add(move.getEndPosition());
                }
            }
            BoardPrinter.drawBoard(activeGame.game(), boardPerspective(), highlightedSquares);
        } catch (IllegalArgumentException exception) {
            System.out.println("Use a board square like e2.");
        }
    }

    private void resign(String[] arguments) {
        if (arguments.length !=1) {
            System.out.println("Usage: resign");
            return;
        }
        if (playerColor==null) {
            System.out.println("Observers cannot resign");
            return;
        }
        System.out.println("Are you sure you want to resign? (YES/NO): ");
        if (!scanner.hasNextLine()) {
            leaveGame();
            quitClient.run();
            return;
        }

        String answer = scanner.nextLine().trim().toLowerCase(Locale.ROOT);
        if (answer.equals("yes") || answer.equals("y")) {
            sendCommand(UserGameCommand.CommandType.RESIGN, null);
        } else {
            System.out.println("Resignation cancelled.");
        }
    }

    private void leaveGame() {
        if (activeGame!=null && webSocketCommunicator!=null) {
            sendCommand(UserGameCommand.CommandType.LEAVE, null);
        }

        if (webSocketCommunicator!=null) {
            try {
                webSocketCommunicator.close();
            } catch (RuntimeException exception) {
                System.out.println("The WebSocket connection closed unexpectedly.");
            }
        }

        clearGame();
        returnToLobby.run();
        System.out.println("Left the game.");
    }

    private boolean sendCommand(UserGameCommand.CommandType commandType, ChessMove move) {
        if (webSocketCommunicator==null || authToken==null || activeGame==null) {
            System.out.println("There is no active game connection.");
            return false;
        }
        try {
            webSocketCommunicator.sendCommand(new UserGameCommand(commandType, authToken, activeGame.gameID(), move));
            return true;
        } catch (RuntimeException exception) {
            System.out.println("Could not process game command. Please check the server connection.");
            return false;
        }
    }

    private ChessGame.TeamColor boardPerspective() {
        if (playerColor == null) {
            return ChessGame.TeamColor.WHITE;
        }
        return playerColor;
    }

    private void clearGame() {
        authToken=null;
        activeGame=null;
        playerColor=null;
        webSocketCommunicator=null;
    }

    @Override
    public void notify(ServerMessage message) {
        if (message == null) {
            return;
        }

        switch (message.getServerMessageType()) {
            case LOAD_GAME -> {
                GameData game = activeGame;
                if (game==null || message.getGame()==null) {
                    return;
                }
                activeGame = new GameData(game.gameID(), game.whiteUsername(), game.blackUsername(), game.gameName(), message.getGame());
                ChessGame.TeamColor perspective;
                if (playerColor == null) {
                    perspective = ChessGame.TeamColor.WHITE;
                } else {
                    perspective = playerColor;
                }

                System.out.println();
                BoardPrinter.drawBoard(message.getGame(), perspective, null);
            }
            case NOTIFICATION -> System.out.println(message.getMessage());
            case ERROR -> System.out.println(message.getErrorMessage());
        }
    }

    @Override
    public void onError(Throwable error) {
        System.out.println(("Websocket error: " + error.getMessage()));
    }

    @Override
    public void onClose(int statusCode, String reason) {
        String closeReason;
        if (reason==null || reason.isBlank()) {
            closeReason = "(No reason provided)";
        } else {
            closeReason = reason;
        }
        System.out.printf("Websocket connection closed. Code: %d. Reason %s%n", statusCode, closeReason);
    }


}
