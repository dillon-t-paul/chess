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

public class GameplayActions implements ServerMessageObserver {
    private final int serverPort;
    private final Scanner scanner;
    private final Runnable printPrompt;
    private final Runnable returnToLobby;
    private final Runnable quitClient;
    private String authToken;

    private volatile GameData activeGame;
    private volatile ChessGame.TeamColor playerColor;
    private WebSocketCommunicator webSocketCommunicator;

    public GameplayActions(int serverPort, Scanner scanner, Runnable printPrompt, Runnable returnToLobby, Runnable quitClient) {
        this.serverPort = serverPort;
        this.scanner = scanner;
        this.printPrompt = printPrompt;
        this.returnToLobby = returnToLobby;
        this.quitClient = quitClient;
    }

    public void startGame(AuthData authData, GameData game, ChessGame.TeamColor color) {
        this.authToken = authToken;
        this.activeGame = activeGame;
        this.playerColor = color;

        WebSocketCommunicator connection = new WebSocketCommunicator(serverPort, this);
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
        BoardPrinter.drawBoard(activeGame.game(), boardPerspective());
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

    }

    private void resign(String[] arguments) {

    }

    private void leaveGame() {

    }

    private boolean sendCommand(UserGameCommand.CommandType makeMove, ChessMove move) {
        return false;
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

                BoardPrinter.drawBoard(message.getGame(), perspective);
            }
            case NOTIFICATION -> System.out.println(message.getMessage());
            case ERROR -> System.out.println(message.getErrorMessage());
        }
    }

    @Override
    public void onError(Throwable error) {
        System.out.println(("Websocket error: " + error.getMessage()));
    }


}
