package client;

import datamodels.AuthData;
import datamodels.GameData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class ClientMainTests {

    @Test
    void runRoutesCommandsAcrossLoginAndLobbyStates() {
        FakeServerFacade facade = new FakeServerFacade();
        Scanner input = new Scanner("""
                help
                invalid-command
                register alice password alice@example.com
                help
                list
                create Practice
                logout
                quit
                """);

        new ClientMain(facade, input).run();

        assertEquals(1, facade.registerCalls);
        assertEquals(1, facade.listCalls);
        assertEquals(1, facade.createCalls);
        assertEquals("Practice", facade.createdGameName);
        assertEquals("token-alice", facade.loggedOutToken);
    }

    @Test
    void runAcceptsLoginAndStopsWhenInputEnds() {
        FakeServerFacade facade = new FakeServerFacade();
        new ClientMain(facade, new Scanner("login alice password\n")).run();

        assertEquals(1, facade.loginCalls);
    }

    @Test
    void runHandlesLoginRequestFailureAndContinuesToQuit() {
        FakeServerFacade facade = new FakeServerFacade();
        facade.loginFailure = new IOException("server unavailable");

        assertDoesNotThrow(() -> new ClientMain(facade, new Scanner("login alice password\nquit\n")).run());
        assertEquals(1, facade.loginCalls);
    }

    private static class FakeServerFacade extends ServerFacade {
        private int registerCalls;
        private int loginCalls;
        private int listCalls;
        private int createCalls;
        private String createdGameName;
        private String loggedOutToken;
        private Exception loginFailure;

        FakeServerFacade() {
            super(0);
        }

        @Override
        public AuthData register(String username, String password, String email) {
            registerCalls++;
            return new AuthData(username, "token-" + username);
        }

        @Override
        public AuthData login(String username, String password) throws IOException {
            loginCalls++;
            if (loginFailure instanceof IOException ioException) {
                throw ioException;
            }

            return new AuthData(username, "token-" + username);
        }

        @Override
        public void logout(String authToken) {
            loggedOutToken = authToken;
        }

        @Override
        public List<GameData> listGames(String authToken) {
            listCalls++;
            return List.of();
        }

        @Override
        public int createGame(String authToken, String gameName) {
            createCalls++;
            createdGameName = gameName;
            return 1;
        }
    }
}