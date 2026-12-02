package server;

import com.google.gson.JsonParseException;
import dataaccess.DataAccessException;
import dataaccess.sql.SQLDataAccess;
import datamodels.*;
import io.javalin.*;
import io.javalin.http.Context;

import java.util.*;
import java.time.Duration;
import com.google.gson.Gson;

import services.GamePlayService;
import services.ServiceActions;
import services.ServiceException;

import dataaccess.DataAccess;

public class Server {
    private static final Gson GSON = new Gson();

    private final Javalin javalin;
    private final ServiceActions serviceActions;
    private final GamePlayService gamePlayService;
    private final ChessWebsocketHandler chessWebsocketHandler;

    private static DataAccess createSQLDataAccess() {
        try {
            return new SQLDataAccess();
        } catch (DataAccessException exception) {
            throw new IllegalStateException("Unable to initialize SQL Data Access", exception);
        }
    }

    public Server() {
        this(createSQLDataAccess());
    }

    public Server(DataAccess dataAccess) {

        javalin = Javalin.create(config -> {
            config.staticFiles.add("web");
            config.jetty.modifyWebSocketServletFactory(factory -> factory.setIdleTimeout(Duration.ofMinutes(30)));
        });
        serviceActions = new ServiceActions(dataAccess);
        gamePlayService = new GamePlayService(dataAccess);
        chessWebsocketHandler = new ChessWebsocketHandler(gamePlayService);

        // Register your endpoints and exception handlers here.
        javalin.delete("/db", this::clear);
        javalin.post("/user", this::register);
        javalin.post("/session", this::login);
        javalin.delete("/session", this::logout);
        javalin.get("/game", this::listGames);
        javalin.post("/game", this::createGame);
        javalin.put("/game", this::joinGame);

        javalin.ws("/ws", ws -> {
            ws.onConnect(chessWebsocketHandler::onConnect);
            ws.onMessage(chessWebsocketHandler::onMessage);
            ws.onClose(chessWebsocketHandler::onClose);
        });
    }

    private void clear(Context context) {
        try {
            serviceActions.resetDB();
            sendJson(context, 200, "{}");
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void register(Context context) {
        // call to the service and register
        try {
            UserData user = GSON.fromJson(context.body(), UserData.class);
            if (user == null) {
                throw new ServiceException(400, "Error: bad request");
            }
            var authData = serviceActions.registerUser(user.username(), user.password(), user.email());
            sendJson(context, 200, GSON.toJson(authData));
        } catch (ServiceException exception) {
            sendError(context, exception.status(), exception.getMessage());
        } catch (JsonParseException | IllegalStateException exception) {
            sendError(context, 400, "Error: bad request");
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void login(Context context) {
        try {
            UserData user = GSON.fromJson(context.body(), UserData.class);
            if (user == null) {
                throw new ServiceException(400, "Error: bad request");
            }
            var authData = serviceActions.loginUser(user.username(), user.password());
            sendJson(context, 200, GSON.toJson(authData));
        } catch (ServiceException exception) {
            sendError(context, exception.status(), exception.getMessage());
        } catch (JsonParseException | IllegalStateException exception) {
            sendError(context, 400, "Error: bad request");
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void logout(Context context) {
        try {
            String authToken = context.header("authorization");
            serviceActions.logoutUser(authToken);
            sendJson(context, 200, "{}");
        } catch (ServiceException exception) {
            sendError(context, exception.status(), exception.getMessage());
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void listGames(Context context) {
        try {
            String authToken = context.header("authorization");
            List<GameData> gameList = gamePlayService.listGame(authToken);

            var returnData = String.format("{ \"games\": %s }", GSON.toJson(gameList));
            sendJson(context, 200, returnData);

        } catch (ServiceException exception) {
            sendError(context, exception.status(), exception.getMessage());
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void createGame(Context context) {
        try {
            var authToken = context.header("authorization");
            String reqJson = context.body();
            var data = GSON.fromJson(reqJson, GameData.class);
            int gameID = gamePlayService.createGame(authToken, data.gameName());
            var gameData = String.format("{\"gameID\": %d }", gameID);
            sendJson(context, 200, gameData);

        } catch (ServiceException exception) {
            sendError(context, exception.status(), exception.getMessage());
        } catch (JsonParseException | IllegalStateException exception) {
            sendError(context, 400, "Error: bad request");
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void joinGame(Context context) {
        try {
            var authToken = context.header("authorization");
            String reqJson = context.body();
            var data = GSON.fromJson(reqJson, JoinData.class);
            gamePlayService.joinGame(authToken, data.playerColor(), data.gameID());
            sendJson(context, 200, "{}");

        } catch (ServiceException exception) {
            sendError(context, exception.status(), exception.getMessage());
        } catch (JsonParseException | IllegalStateException exception) {
            sendError(context, 400, "Error: bad request");
        } catch (Exception exception) {
            sendError(context, 500, "Error: internal server error");
        }
    }

    private void sendError(Context context, int status, String message) {
        Map<String, String> response = new LinkedHashMap<>();
        response.put("message", message);
        sendJson(context, status, GSON.toJson(response));
    }

    private void sendJson(Context context, int status, String body) {
        context.status(status).contentType("application/json").result(body);
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
