package client;

import chess.*;
import client.websocket.ServerMessageObserver;
import client.websocket.WebSocketCommunicator;
import datamodels.AuthData;
import datamodels.GameData;
import ui.BoardPrinter;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.awt.image.renderable.RenderableImage;
import java.util.Locale;
import java.util.Scanner;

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

    }

    private void redrawBoard() {

    }

    private void makeMove(String[] arguments) {

    }

    private void highlightMoves(String[] arguments) {

    }

    private void resign(String[] arguments) {

    }

    private void leaveGame() {

    }

    private boolean sendCommand() {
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
