package client;

import chess.ChessGame;
import client.websocket.WebSocketCommunicator;
import dataaccess.DataAccessException;
import dataaccess.sql.SQLDataAccess;
import datamodels.AuthData;
import datamodels.GameData;
import org.junit.jupiter.api.*;
import server.Server;

import java.util.Scanner;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class GameLobbyActionsTests {
    private static Server server;
    private static ServerFacade facade;
    private static SQLDataAccess dataAccess;

    private FakeGameplayActions gameplayActions;
    private AtomicReference<Exception> requestFailure;
    private AtomicBoolean enteredPlayerGame;
    private AtomicBoolean enteredObserverMode;
    private GameLobbyActions actions;

    @BeforeAll
    static void startServer() throws DataAccessException {
        dataAccess = new SQLDataAccess();
        server = new Server(dataAccess);
        facade = new ServerFacade(server.run(0));
    }

    @BeforeEach
    void setUp() throws DataAccessException {
        dataAccess.clear();
        gameplayActions = new FakeGameplayActions();
        requestFailure = new AtomicReference<>();
        enteredPlayerGame = new AtomicBoolean(false);
        enteredObserverMode = new AtomicBoolean(false);
        actions = new GameLobbyActions(facade, gameplayActions, requestFailure::set,
                () -> enteredPlayerGame.set(true), () -> enteredObserverMode.set(true));
    }

    @AfterAll
    static void stopServer() {
        server.stop();
    }

    @Test
    void createGameCreatesGame() throws Exception {
        AuthData auth = registerPlayer("player1");
        actions.createGame(auth, "create Practice");

        assertEquals(1, facade.listGames(auth.authToken()).size());
        assertNull(requestFailure.get());
    }

    @Test
    void createGameRejectsBlankName() throws Exception {
        AuthData auth = registerPlayer("player1");
        actions.createGame(auth, "create ");

        assertTrue(facade.listGames(auth.authToken()).isEmpty());
        assertNull(requestFailure.get());
    }

    @Test
    void createGameRejectsNameAlreadyInCurrentList() throws Exception {
        AuthData auth = registerPlayer("player1");
        actions.createGame(auth, "create Practice");
        actions.listGames(auth, new String[] {"list"});
        actions.createGame(auth, "create Practice");

        assertEquals(1, facade.listGames(auth.authToken()).size());
        assertNull(requestFailure.get());
    }

    @Test
    void listGamesRejectsExtraArguments() throws Exception {
        AuthData auth = registerPlayer("player1");
        actions.listGames(auth, new String[] {"list", "extra"});

        assertNull(requestFailure.get());
    }

    @Test
    void playGameRequiresGamesToBeListedFirst() throws Exception {
        AuthData auth = registerPlayer("player1");
        createGame(auth, "Practice");
        actions.playGame(auth, new String[] {"play", "1", "WHITE"});

        assertFalse(enteredPlayerGame.get());
        assertEquals(0, gameplayActions.startCount);
    }

    @Test
    void playGameRejectsInvalidGameNumber() throws Exception {
        AuthData auth = registerPlayer("player1");
        createGame(auth, "Practice");
        actions.listGames(auth, new String[] {"list"});
        actions.playGame(auth, new String[] {"play", "not-a-number", "WHITE"});

        assertFalse(enteredPlayerGame.get());
        assertEquals(0, gameplayActions.startCount);
    }

    @Test
    void playGameRejectsInvalidColor() throws Exception {
        AuthData auth = registerPlayer("player1");
        createGame(auth, "Practice");
        actions.listGames(auth, new String[] {"list"});
        actions.playGame(auth, new String[] {"play", "1", "GREEN"});

        assertFalse(enteredPlayerGame.get());
        assertEquals(0, gameplayActions.startCount);
    }

    @Test
    void playGameJoinsAndStartsGameplay() throws Exception {
        AuthData auth = registerPlayer("player1");
        int gameID = createGame(auth, "Practice");
        actions.listGames(auth, new String[] {"list"});
        actions.playGame(auth, new String[] {"play", "1", "WHITE"});
        GameData storedGame = dataAccess.getGameData(gameID);

        assertEquals("player1", storedGame.whiteUsername());
        assertTrue(enteredPlayerGame.get());
        assertEquals(1, gameplayActions.startCount);
        assertEquals(auth, gameplayActions.lastAuth);
        assertEquals(gameID, gameplayActions.lastGame.gameID());
        assertEquals(ChessGame.TeamColor.WHITE, gameplayActions.lastColor);
        assertNull(requestFailure.get());
    }

    @Test
    void observeGameStartsGameplayAsObserver() throws Exception {
        AuthData auth = registerPlayer("player1");
        int gameID = createGame(auth, "Practice");
        actions.listGames(auth, new String[] {"list"});
        actions.observeGame(auth, new String[] {"observe", "1"});

        assertTrue(enteredObserverMode.get());
        assertEquals(1, gameplayActions.startCount);
        assertEquals(gameID, gameplayActions.lastGame.gameID());
        assertNull(gameplayActions.lastColor);
        assertNull(requestFailure.get());
    }

    @Test
    void observeGameRejectsWrongNumberOfArguments() throws Exception {
        AuthData auth = registerPlayer("player1");
        actions.observeGame(auth, new String[] {"observe"});

        assertFalse(enteredObserverMode.get());
        assertEquals(0, gameplayActions.startCount);
    }

    private AuthData registerPlayer(String username) throws Exception {
        return facade.register(username, "password", username + "@example.com");
    }

    private int createGame(AuthData auth, String name) throws Exception {
        return facade.createGame(auth.authToken(), name);
    }

    private static class FakeGameplayActions extends GameplayActions {
        private int startCount;
        private AuthData lastAuth;
        private GameData lastGame;
        private ChessGame.TeamColor lastColor;

        FakeGameplayActions() {
            super(0, new Scanner(""), () -> {}, () -> {}, () -> {}, WebSocketCommunicator::new);
        }

        @Override
        public void startGame(AuthData auth, GameData game, ChessGame.TeamColor color) {
            startCount++;
            lastAuth = auth;
            lastGame = game;
            lastColor = color;
        }
    }
}