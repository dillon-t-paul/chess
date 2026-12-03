package client;

import chess.ChessGame;
import datamodels.AuthData;
import datamodels.GameData;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class GameLobbyActions {
    private final ServerFacade serverFacade;
    private final GameplayActions gameplayActions;
    private final Consumer<Exception> requestFailure;
    private final Runnable enterPlayerGame;
    private final Runnable enterObserverMode;
    private List<GameData> currentGames = List.of();

    public GameLobbyActions(ServerFacade serverFacade, GameplayActions gameplayActions, Consumer<Exception> requestFailure,
                            Runnable enterPlayerGame, Runnable enterObserverMode) {
        this.serverFacade = serverFacade;
        this.gameplayActions = gameplayActions;
        this.requestFailure = requestFailure;
        this.enterPlayerGame = enterPlayerGame;
        this.enterObserverMode = enterObserverMode;
    }

    public void createGame(AuthData authData, String input) {
        String gameName = input.substring("create".length()).trim();

        if (gameName.isEmpty()) {
            System.out.println("Usage: create <NAME>");
            return;
        }

        for (GameData existingGame : currentGames) {
            if (existingGame.gameName().equalsIgnoreCase(gameName)) {
                System.out.println("Game name already in use");
                return;
            }
        }

        try {
            serverFacade.createGame(authData.authToken(), gameName);
            currentGames = List.of();
            System.out.println("Created game: " + gameName);
        } catch (Exception exception) {
            requestFailure.accept(exception);
        }
    }

    public void listGames(AuthData authData, String[] arguments) {
        if (arguments.length != 1) {
            System.out.println("Usage: list");
            return;
        }

        try {
            List<GameData> games = serverFacade.listGames(authData.authToken());
            currentGames = List.copyOf(games);
            displayGames(currentGames);
        } catch (Exception exception) {
            requestFailure.accept(exception);
        }
    }

    public void playGame(AuthData authData, String[] arguments) {
        if (arguments.length !=3) {
            System.out.println("Usage: play <NUMBER> <WHITE|BLACK>");
            return;
        }
        GameData selectedGame = selectGame(arguments[1]);
        if (selectedGame == null) {
            return;
        }
        ChessGame.TeamColor color;
        try {
            color = ChessGame.TeamColor.valueOf(arguments[2].toUpperCase(Locale.ROOT));
            serverFacade.joinGame(authData.authToken(), color, selectedGame.gameID());
            enterPlayerGame.run();
            System.out.println("Joined " + selectedGame.gameName() + " as " + color + ".");
            gameplayActions.startGame(authData, selectedGame, color);
        } catch (IllegalArgumentException exception) {
            System.out.println("Choose WHITE or BLACK");
        } catch (Exception exception) {
            requestFailure.accept(exception);
        }
    }

    public void observeGame(AuthData authData, String[] arguments) {
        if (arguments.length != 2) {
            System.out.println("Usage: observe <NUMBER>");
            return;
        }

        GameData selectedGame = selectGame(arguments[1]);
        if (selectedGame == null) {
            return;
        }
        enterObserverMode.run();
        System.out.println("Observing " + selectedGame.gameName() + ".");
        gameplayActions.startGame(authData, selectedGame, null);
    }

    private void displayGames(List<GameData> games) {
        if (games.isEmpty()) {
            System.out.println("There are no games.");
            return;
        }

        for (int i=0; i < games.size(); i++) {
            GameData game = games.get(i);

            System.out.printf(
                    "%d. %s (White: %s, Black: %s)%n", i + 1, game.gameName(),
                    playerName(game.whiteUsername()), playerName(game.blackUsername())
            );
        }
    }

    private GameData selectGame(String number) {
        if(currentGames.isEmpty()) {
            System.out.println("Use list first to see available games");
            return null;
        }

        int selection;
        try {
            selection = Integer.parseInt(number);
        } catch (NumberFormatException exception) {
            System.out.println("Input a game number, like 1.");
            return null;
        }

        if (selection <1 || selection > currentGames.size()) {
            System.out.println("That game number isn't in the list.");
            return null;
        }
        return currentGames.get(selection-1);
    }

    private String playerName(String username) {
        if (username == null) {
            return "open";
        } else {
            return username;
        }
    }

}
