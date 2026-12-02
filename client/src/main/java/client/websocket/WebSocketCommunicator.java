package client.websocket;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

public class WebSocketCommunicator implements WebSocket.Listener {
    private static final Gson GSON = new Gson();
    private final URI serverURI;
    private final ServerMessageObserver observer;
    private final StringBuilder incomingText = new StringBuilder();

    private volatile WebSocket webSocket;
    private volatile boolean closeRequestedByClient;

    public WebSocketCommunicator(int port, ServerMessageObserver obeserver) {
        this.serverURI = URI.create("ws://localhost:" + port + "/ws");
        this.observer = obeserver;
    }

    public CompletableFuture<Void> connect(String authToken, int gameID) {
        return HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(serverURI, this).thenAccept(socket -> {
                    webSocket = socket; sendCommand(new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, gameID, null));
                });
    }

    public void sendCommand(UserGameCommand command) {
        WebSocket socket = webSocket;
        if (socket == null) {
            throw new IllegalStateException("Websocket isn't connected");
        }
        socket.sendText(GSON.toJson(command), true);
    }

    public void close() {
        WebSocket socket = webSocket;
        if (socket != null) {
            closeRequestedByClient=true;
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "Client closing connection");
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        this.webSocket = webSocket;
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        synchronized (incomingText) {
            incomingText.append(data);
            if (last) {
                handleText(incomingText.toString());
                incomingText.setLength(0);
            }
        }
        webSocket.request(1);
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        this.webSocket = null;
        if (!closeRequestedByClient) {
            observer.onClose(statusCode, reason);
        }
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        this.webSocket = null;
        observer.onError(error);
    }

    void handleText(String json) {
        try {
            ServerMessage message = GSON.fromJson(json, ServerMessage.class);
            if (message==null) {
                observer.onError(new IllegalArgumentException("Server sent an empty message"));
                return;
            }
            observer.notify(message);
        } catch (JsonParseException exception) {
            observer.onError(exception);
        }
    }
}
