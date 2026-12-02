package client;

import chess.ChessGame;
import dataaccess.DataAccessException;
import dataaccess.sql.SQLDataAccess;
import datamodels.AuthData;
import datamodels.GameData;
import org.junit.jupiter.api.*;
import server.Server;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class PlayerActionsTests {
    private static Server server;
    private static ServerFacade facade;
    private static SQLDataAccess dataAccess;

    private AtomicReference<AuthData> loggedIn;
    private AtomicReference<Exception> failure;
    private AtomicBoolean loggedOut;
    private PlayerActions actions;

    @BeforeAll
    static void startServer() throws DataAccessException {
        dataAccess = new SQLDataAccess();
        server = new Server(dataAccess);
        var port = server.run(0);
        facade = new ServerFacade(port);
    }

    @BeforeEach
    void setUp() throws DataAccessException {
        dataAccess.clear();
        loggedIn = new AtomicReference<>();
        failure = new AtomicReference<>();
        loggedOut = new AtomicBoolean(false);
        actions = new PlayerActions(facade, failure::set, loggedIn::set, () -> loggedOut.set(true));
    }

    @AfterAll
    static void stopServer() {
        server.stop();
    }

    @Test
    void registerReportsSuccessfulLogin() {
        actions.register(new String[] {"register", "player1", "password", "p1@example.com"});

        assertNotNull(loggedIn.get());
        assertEquals("player1", loggedIn.get().username());
        assertNotNull(loggedIn.get().authToken());
        assertNull(failure.get());
    }

    @Test
    void registerRejectsWrongNumberOfArguments() {
        actions.register(new String[] {"register", "player1"});

        assertNull(loggedIn.get());
        assertNull(failure.get());
    }

    @Test
    void registerReportsServerFailure() throws Exception {
        facade.register("player1", "password", "p1@example.com");
        actions.register(new String[] {"register", "player1", "another-password", "other@example.com"});

        assertNull(loggedIn.get());
        assertTrue(failure.get() instanceof ServerFacade.ServerException);
    }

    @Test
    void loginReportsSuccessfulLogin() throws Exception {
        facade.register("player1", "password", "p1@example.com");
        actions.login(null, new String[] {"login", "player1", "password"});

        assertNotNull(loggedIn.get());
        assertEquals("player1", loggedIn.get().username());
        assertNotNull(loggedIn.get().authToken());
        assertNull(failure.get());
    }

    @Test
    void loginReportsServerFailure() {
        actions.login(null, new String[] {"login", "unknown", "password"});

        assertNull(loggedIn.get());
        assertTrue(failure.get() instanceof ServerFacade.ServerException);
    }

    @Test
    void loginRejectsWrongNumberOfArguments() {
        actions.login(null, new String[] {"login", "player1"});

        assertNull(loggedIn.get());
        assertNull(failure.get());
    }

    @Test
    void logoutReportsSuccess() throws Exception {
        AuthData auth = facade.register("player1", "password", "p1@example.com");
        actions.logout(auth, new String[] {"logout"});

        assertTrue(loggedOut.get());
        assertNull(failure.get());
    }

    @Test
    void logoutRejectsWrongNumberOfArguments() throws Exception {
        AuthData auth = facade.register("player1", "password", "p1@example.com");
        actions.logout(auth, new String[] {"logout", "extra"});

        assertFalse(loggedOut.get());
        assertNull(failure.get());
    }

    @Test
    void logoutReportsServerFailure() {
        AuthData invalidAuth = new AuthData("player1", "invalid-token");
        actions.logout(invalidAuth, new String[] {"logout"});

        assertFalse(loggedOut.get());
        assertTrue(failure.get() instanceof ServerFacade.ServerException);
    }
}
