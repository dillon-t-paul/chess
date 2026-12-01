package server;

import chess.ChessGame;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;
import java.util.*;
import java.util.concurrent.*;

import org.eclipse.jetty.io.ClientConnectionFactory;
import services.GamePlayService;
import services.ServiceException;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

public class ChessWebsocketHandler {
    private static final Gson Gson = new Gson();

    private final GamePlayService gamePlayService;
    private final ConcurrentMap<String, ClientConnection> connectionsById = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, Set<String>> connectionsByGame = new ConcurrentHashMap<>();
    private final ConcurrentMap<Integer, Object> gameLocks = new ConcurrentHashMap<>();

    public ChessWebsocketHandler(GamePlayService gamePlayService) {
        this.gamePlayService = gamePlayService;
    }

    public void onConnect(WsContext context) {

    }

    public void onMessage(WsMessageContext context) {
        String connectionId = getConnectionId(context);
        UserGameCommand command;

        try {
            command = Gson.fromJson(context.message(), UserGameCommand.class);
        } catch (JsonParseException exception) {
            sendError(context, "Error: Invalid command");
            return;
        }

        if (command == null || command.getCommandType()==null || command.getGameID()==null) {
            sendError(context, "Error: invalid command");
            return;
        }

        if (command.getCommandType() == UserGameCommand.CommandType.CONNECT) {
            connect(context, connectionId, command);
            return;
        }

        ClientConnection connection = connectionsById.get(connectionId);
        if (!isAuthorized(context, connection, command)) {
            return;
        }

        synchronized (lockFor(command.getGameID())) {
            try {
                switch (command.getCommandType()) {
                    case MAKE_MOVE -> makeMove(context, connection, command);
                    case LEAVE -> leave(connection, command);
                    case RESIGN -> resign(context, connection, command);
                }
            } catch (ServiceException exception) {
                sendError(context, exception.getMessage());
            } catch (Exception exception) {
                sendError(context, "Error: command could not be completed");
            }
        }

    }

    public void onClose(WsContext context) {
        String connectionId = getConnectionId(context);
        if (connectionId == null) {
            return;
        }
        ClientConnection connection = connectionsById.remove(connectionId);
        if (connection != null) {
            removeConnection(connection);
        }
    }

    private void connect(WsContext context, String connectionId, UserGameCommand command) {
        if (connectionId==null || connectionId.isBlank()) {
            sendError(context, "Error: connection isn't initialized");
            return;
        }

        if (connectionsById.containsKey(connectionId)) {
            sendError(context, "Error: this connection is already connected");
            return;
        }

        try {
            GamePlayService.GameContext gameContext = gamePlayService.getGameContext(command.getAuthToken(), command.getGameID());
            ChessGame.TeamColor playerColor = getPlayerColor(gameContext);
            ClientConnection connection = new ClientConnection(connectionId, command.getAuthToken(), command.getGameID(), gameContext.username(), playerColor, context);

            connectionsById.put(connectionId, connection);
            connectionsByGame.computeIfAbsent(command.getGameID(), ignored -> ConcurrentHashMap.newKeySet()).add(connectionId);

            send(context, ServerMessage.loadGame(gameContext.game().game()));
            String notification;
            if (playerColor == null) {
                notification = gameContext.username() + " joined as an observer.";
            } else {
                notification = gameContext.username() + " joined as " + playerColor + ".";
            }

             broadcast(command.getGameID(), connectionId, ServerMessage.notification(notification));
        } catch (ServiceException exception) {
            sendError(context, exception.getMessage());
        } catch (Exception exception) {
            sendError(context, "Error: connection could not be completed");
        }
    }

    private void makeMove(WsContext context, ClientConnection connection, UserGameCommand command) throws Exception {
        GamePlayService.MoveResult result = gamePlayService.makeMove(command.getAuthToken(), command.getGameID(), command.getMove());

        broadcast(command.getGameID(), null, ServerMessage.loadGame(result.game().game()));
        String moveNotification = connection.username() + " moved from " + command.getMove().getStartPosition() + " to " + command.getMove().getEndPosition() + ".";
        broadcast(command.getGameID(), connection.id(), ServerMessage.notification(moveNotification));

        if (result.checkmate()) {
            broadcast(command.getGameID(), null, ServerMessage.notification(result.checkedPlayer() + " is in checkmate."));
        } else if (result.stalemate()) {
            broadcast(command.getGameID(), null, ServerMessage.notification("This game ended in stalemate."));
        } else if (result.inCheck()) {
            broadcast(command.getGameID(), null, ServerMessage.notification(result.checkedPlayer() + " is in check."));
        }
    }

    private void resign(WsContext context, ClientConnection connection, UserGameCommand command) throws Exception {
        gamePlayService.resign(command.getAuthToken(), command.getGameID());
        broadcast(command.getGameID(), null, ServerMessage.notification(connection.username() + " resigned from the game."));
    }

    private void leave(ClientConnection connection, UserGameCommand command) throws Exception {
        gamePlayService.leaveGame(command.getAuthToken(), command.getGameID());
        removeConnection(connection);
        broadcast(command.getGameID(), null, ServerMessage.notification(connection.username() + " left the game."));
    }

    private void removeConnection(ClientConnection connection) {
        connectionsById.remove(connection.id(), connection);
        Set<String> gameConnections = connectionsByGame.get(connection.gameID());
        if (gameConnections != null) {
            gameConnections.remove(connection.id());
            if (gameConnections.isEmpty()) {
                connectionsByGame.remove(connection.gameID(), gameConnections);
            }
        }
    }

    private boolean isAuthorized(WsContext context, ClientConnection connection, UserGameCommand command) {
        if (connection==null || !connection.gameID().equals(command.getGameID())) {
            sendError(context, "Error: connect to this game before issuing commands");
            return false;
        }
        if (!connection.authToken().equals(command.getAuthToken())) {
            sendError(context, "Error: invalid auth token");
            return false;
        }
        return true;
    }

    private ChessGame.TeamColor getPlayerColor(
            GamePlayService.GameContext gameContext
    ) {
        if (gameContext.username().equals(
                gameContext.game().whiteUsername())) {
            return ChessGame.TeamColor.WHITE;
        }

        if (gameContext.username().equals(
                gameContext.game().blackUsername())) {
            return ChessGame.TeamColor.BLACK;
        }

        return null;
    }

    private void broadcast(Integer gameID, String excludedConnectionId, ServerMessage message) {
        Set<String> connectionIds = connectionsByGame.get(gameID);
        if (connectionIds == null) {
            return;
        }

        for (String id: new ArrayList<>(connectionIds)) {
            if (id.equals(excludedConnectionId)) {
                continue;
            }

            ClientConnection connection = connectionsById.get(id);
            if (connection != null) {
                send(connection.context(), message);
            }
        }
    }

    private String getConnectionId(WsContext context) {
        return context.sessionId();
    }

    private void sendError(WsContext context, String message) {
        ServerMessage error = ServerMessage.error(message);
        send(context, error);
    }

    private void send(WsContext context, ServerMessage message) {
        context.send(Gson.toJson(message));
    }

    private record ClientConnection(String id, String authToken, Integer gameID, String username, ChessGame.TeamColor playerColor, WsContext context) {

    }

    private Object lockFor(Integer gameID) {
        return gameLocks.computeIfAbsent(gameID, ignored -> new Object());
    }

}
