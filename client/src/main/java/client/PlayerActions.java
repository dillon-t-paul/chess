package client;

import datamodels.AuthData;

import java.util.function.Consumer;

public class PlayerActions {
    private final ServerFacade serverFacade;
    private final Consumer<Exception> requestFailure;
    private final Consumer<AuthData> loginSucceeded;
    private final Runnable logoutSucceeded;

    public PlayerActions(ServerFacade serverFacade, Consumer<Exception> requestFailure, Consumer<AuthData> loginSucceeded, Runnable logoutSucceeded) {
        this.serverFacade = serverFacade;
        this.requestFailure = requestFailure;
        this.loginSucceeded = loginSucceeded;
        this.logoutSucceeded = logoutSucceeded;
    }

    public void register(String[] arguments) {
        if (arguments.length != 4) {
            System.out.println("Usage: register <USERNAME> <PASSWORD> <EMAIL>");
            return;
        }

        try {
            AuthData authData = serverFacade.register(arguments[1], arguments[2], arguments[3]);
            loginSucceeded.accept(authData);
        } catch (Exception exception) {
            requestFailure.accept(exception);
        }
    }

    public void login(AuthData authData, String[] arguments) {
        if (arguments.length != 3) {
            System.out.println("Usage: login <USERNAME> <PASSWORD>");
            return;
        }

        try {
            authData = serverFacade.login(arguments[1], arguments[2]);
            loginSucceeded.accept(authData);
        } catch (Exception exception) {
            requestFailure.accept(exception);
        }
    }

    public void logout(AuthData authData, String[] arguments) {
        if (arguments.length != 1) {
            System.out.println("Usage: logout");
            return;
        }

        try {
            serverFacade.logout(authData.authToken());
            authData = null;
            logoutSucceeded.run();
            System.out.println("Logged out.");
        } catch (Exception exception) {
            requestFailure.accept(exception);
        }
    }
}
