package client;

import chess.*;
import datamodels.*;

import java.io.IOException;
import java.util.*;

public class ClientMain {
    private static final int SERVER_PORT=8080;
    private final ServerFacade serverFacade;
    private final Scanner scanner;
    private final GameplayActions gameplayActions;
    private final GameLobbyActions gameLobbyActions;
    private AuthData authData;
    private boolean clientRunning = true;
    private List<GameData> currentGames = List.of();

    private enum ClientState {LOGGED_OUT, LOGGED_IN, IN_GAME, OBSERVING}
    private volatile ClientState state = ClientState.LOGGED_OUT;


    private ClientMain(ServerFacade serverFacade, Scanner scanner) {
        this.serverFacade = serverFacade;
        this.scanner = scanner;
        this.gameplayActions = new GameplayActions(SERVER_PORT, scanner, this::printPrompt, () -> state = ClientState.LOGGED_IN, () -> clientRunning=false);
        this.gameLobbyActions = new GameLobbyActions(serverFacade, gameplayActions, this::handleRequestFailure, () -> state = ClientState.IN_GAME, () -> state = ClientState.OBSERVING);
    }

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            ClientMain client = new ClientMain(new ServerFacade(SERVER_PORT), scanner);
            client.run();
        }
    }

    private void run() {
        while (clientRunning) {
            switch (state) {
                case LOGGED_OUT -> runPrelogin();
                case LOGGED_IN -> runPostLogin();
                case IN_GAME, OBSERVING -> gameplayActions.runGameplay();
            }
        }
    }

    private void runPrelogin() {
        System.out.println("Welcome to 240 Chess.");

        while (clientRunning && authData == null) {
            printPrompt();

            if (!scanner.hasNextLine()) {
                clientRunning = false;
                return;
            }

            String input = scanner.nextLine().trim();
            if (input.isEmpty()) {
                continue;
            }

            String[] arguments = input.split("\\s+");
            String command = arguments[0].toLowerCase(Locale.ROOT);

            switch (command) {
                case "help" -> printPreloginHelp();
                case "register" -> register(arguments);
                case "login" -> login(arguments);
                case "quit" -> clientRunning = false;
                default -> System.out.println("Unknown/Invalid command. Type help to see the available commands.");
            }
        }

        if (authData != null) {
            System.out.println("Logged in as " + authData.username());
        }
    }

    private void runPostLogin() {
        printPrompt();

        if (!scanner.hasNextLine()) {
            clientRunning = false;
            return;
        }

        String input = scanner.nextLine().trim();
        if (input.isEmpty()) {
            return;
        }

        String[] arguments = input.split("\\s+");
        String command = arguments[0].toLowerCase(Locale.ROOT);

        switch (command) {
            case "help" -> printPostloginHelp();
            case "logout" -> logout(arguments);
            case "create" -> gameLobbyActions.createGame(authData, input);
            case "list" -> gameLobbyActions.listGames(authData, arguments);
            case "play" -> gameLobbyActions.playGame(authData, arguments);
            case "observe" -> gameLobbyActions.observeGame(authData, arguments);
            case "quit" -> clientRunning = false;
            default -> System.out.println("Unknown/Invalid command. Type help to see the available commands.");
        }
    }

    private void register(String[] arguments) {
        if (arguments.length != 4) {
            System.out.println("Usage: register <USERNAME> <PASSWORD> <EMAIL>");
            return;
        }

        try {
            authData = serverFacade.register(arguments[1], arguments[2], arguments[3]);
            state = ClientState.LOGGED_IN;
        } catch (Exception exception) {
            handleRequestFailure(exception);
        }
    }

    private void login(String[] arguments) {
        if (arguments.length != 3) {
            System.out.println("Usage: login <USERNAME> <PASSWORD>");
            return;
        }

        try {
            authData = serverFacade.login(arguments[1], arguments[2]);
            state = ClientState.LOGGED_IN;
        } catch (Exception exception) {
            handleRequestFailure(exception);
        }
    }

    private void logout(String[] arguments) {
        if (arguments.length != 1) {
            System.out.println("Usage: logout");
            return;
        }

        try {
            serverFacade.logout(authData.authToken());
            authData = null;
            state = ClientState.LOGGED_OUT;
            System.out.println("Logged out.");
        } catch (Exception exception) {
            handleRequestFailure(exception);
        }
    }

    private void printPreloginHelp() {
        System.out.println("register <USERNAME> <PASSWORD> <EMAIL> - create an account");
        System.out.println("login <USERNAME> <PASSWORD> - log in");
        System.out.println("quit - exit the client");
        System.out.println("help - show these commands");
    }

    private void printPostloginHelp() {
        System.out.println("create <NAME> - create a game");
        System.out.println("list - list games");
        System.out.println("logout - log out");
        System.out.println("play <NUMBER> <WHITE|BLACK> - join a game");
        System.out.println("observe <NUMBER> - observe a game");
        System.out.println("quit - exit the client");
        System.out.println("help - show these commands");
    }

    private void handleRequestFailure(Exception exception) {
        if (exception instanceof ServerFacade.ServerException serverException) {
            System.out.println(serverException.getMessage());
        } else if (exception instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            clientRunning = false;
            System.out.println("The request was interrupted.");
        } else if (exception instanceof IOException) {
            System.out.println(
                    "Could not connect to the Chess server. Make sure it is running."
            );
        } else {
            System.out.println("The request could not be completed.");
        }
    }

    private void printPrompt() {
        System.out.print("[" + state + "] >>> ");
    }


}