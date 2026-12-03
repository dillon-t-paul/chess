package client;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import client.websocket.ServerMessageObserver;
import client.websocket.WebSocketCommunicator;
import datamodels.AuthData;
import datamodels.GameData;
import org.junit.jupiter.api.Test;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class GameplayActionsTests {
    private static final AuthData AUTH = new AuthData("player1", "test-token");
    private static final GameData GAME = new GameData(42, "player1", null, "Practice", new ChessGame());

    private FakeCommunicator communicator;
    private AtomicBoolean returnedToLobby;
    private AtomicBoolean clientQuit;
    private GameplayActions actions;

    private void setUp(String input) {
        returnedToLobby = new AtomicBoolean(false);
        clientQuit = new AtomicBoolean(false);

        actions = new GameplayActions(8080, new Scanner(input), () -> {}, () -> returnedToLobby.set(true), () -> clientQuit.set(true),
                (port, observer) -> {communicator = new FakeCommunicator(port, observer); return communicator;}
        );
    }

    @Test
    void moveCommandSendsParsedMove() {
        setUp("move e2 e4\n");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);
        actions.runGameplay();

        assertEquals(1, communicator.commands.size());

        UserGameCommand command = communicator.commands.get(0);
        assertEquals(UserGameCommand.CommandType.MAKE_MOVE, command.getCommandType());
        assertEquals("test-token", command.getAuthToken());
        assertEquals(42, command.getGameID());
        assertEquals(new ChessMove(new ChessPosition(2, 5), new ChessPosition(4, 5), null), command.getMove());
    }

    @Test
    void invalidMoveDoesNotSendCommand() {
        setUp("move e9 e4\n");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);
        actions.runGameplay();

        assertTrue(communicator.commands.isEmpty());
    }

    @Test
    void resigningPlayerMustConfirm() {
        setUp("resign\nyes\n");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);
        actions.runGameplay();

        assertEquals(1, communicator.commands.size());
        assertEquals(UserGameCommand.CommandType.RESIGN, communicator.commands.get(0).getCommandType());
    }

    @Test
    void observerCannotResign() {
        setUp("resign\n");
        actions.startGame(AUTH, GAME, null);
        actions.runGameplay();

        assertTrue(communicator.commands.isEmpty());
    }

    @Test
    void leaveSendsCommandClosesConnectionAndReturnsToLobby() {
        setUp("leave\n");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);
        actions.runGameplay();

        assertEquals(UserGameCommand.CommandType.LEAVE, communicator.commands.get(0).getCommandType());
        assertTrue(communicator.closed);
        assertTrue(returnedToLobby.get());
    }

    @Test
    void failedConnectionReturnsToLobby() {
        setUp("");
        communicator = null;

        actions = new GameplayActions(8080, new Scanner(""), () -> {}, () -> returnedToLobby.set(true), () -> clientQuit.set(true),
                (port, observer) -> {FakeCommunicator fake = new FakeCommunicator(port, observer);fake.failConnect = true;
            communicator = fake; return fake;});
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);

        assertTrue(returnedToLobby.get());
    }

    @Test
    void boardAndHighlightCommandsRunForActiveGame() {
        setUp("board\nhighlight e2\n");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);
        actions.runGameplay();
        actions.runGameplay();

        assertTrue(communicator.commands.isEmpty());
    }

    @Test
    void serverMessagesAndErrorsAreAccepted() {
        setUp("");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);

        assertDoesNotThrow(() -> actions.notify(null));
        assertDoesNotThrow(() -> actions.notify(ServerMessage.loadGame(new ChessGame())));
        assertDoesNotThrow(() -> actions.notify(ServerMessage.notification("joined")));
        assertDoesNotThrow(() -> actions.notify(ServerMessage.error("problem")));
        assertDoesNotThrow(() -> actions.onError(new RuntimeException("test error")));
    }

    @Test
    void emptyInputEndsGameplayAndQuitsClient() {
        setUp("");
        actions.startGame(AUTH, GAME, ChessGame.TeamColor.WHITE);
        actions.runGameplay();

        assertTrue(clientQuit.get());
        assertTrue(returnedToLobby.get());
    }

    private static class FakeCommunicator extends WebSocketCommunicator {
        private final List<UserGameCommand> commands = new ArrayList<>();
        private boolean closed;
        private boolean failConnect;

        FakeCommunicator(int port, ServerMessageObserver observer) {
            super(port, observer);
        }

        @Override
        public CompletableFuture<Void> connect(String authToken, int gameID) {
            if (failConnect) {
                return CompletableFuture.failedFuture(new IllegalStateException("connection failed"));
            }
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void sendCommand(UserGameCommand command) {
            commands.add(command);
        }

        @Override
        public void close() {
            closed = true;
        }
    }
}