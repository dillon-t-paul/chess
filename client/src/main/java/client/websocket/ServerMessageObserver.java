package client.websocket;

import websocket.messages.ServerMessage;

public interface ServerMessageObserver {
    void notify(ServerMessage message);
    default void onError(Throwable error){}
    default void onClose(int statusCode, String reason) {}
}
