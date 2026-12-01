package client.websocket;

import com.google.gson.Gson;
import websocket.commands.UserGameCommand;

import java.net.URI;
import java.net.http.WebSocket;
import java.util.concurrent.CompletableFuture;

public class WebSocketCommunicator implements WebSocket.Listener {
    private static final Gson GSON = new Gson();
    private final URI serverURI;
    private final ServerMessageObserver observer;
    private final StringBuilder incomingText = new StringBuilder();

    private volatile WebSocket webSocket;

    public WebSocketCommunicator(int port, ServerMessageObserver obeserver) {
        this.serverURI = URI.create("ws://loalhost:" + port + "/ws");
        this.observer = obeserver;
    }

    public CompletableFuture<Void> connect(String authToken, int gameID) {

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
            socket.sendClose(WebSocket.NORMAL_CLOSURE, "Client closing connection");
        }
    }
}
