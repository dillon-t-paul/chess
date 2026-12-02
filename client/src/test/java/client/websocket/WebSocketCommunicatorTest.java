package client.websocket;

import org.junit.jupiter.api.Test;
import websocket.messages.ServerMessage;
import websocket.messages.ServerMessage.ServerMessageType;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketCommunicatorTest {
    @Test
    void parsesServerMessageAndNotifiesObserver() {
        AtomicReference<ServerMessage> received = new AtomicReference<>();
        WebSocketCommunicator communicator = new WebSocketCommunicator(8080, received::set);

        communicator.handleText("""
                {
                  "serverMessageType": "NOTIFICATION",
                  "message": "Riley joined as WHITE."
                }
                """);

        assertNotNull(received.get());
        assertEquals(ServerMessageType.NOTIFICATION, received.get().getServerMessageType());
        assertEquals("Riley joined as WHITE.", received.get().getMessage());
    }

    @Test
    void reportsMalformedServerMessageToObserver() {
        AtomicReference<Throwable> receivedError = new AtomicReference<>();
        ServerMessageObserver observer = new ServerMessageObserver() {
            @Override
            public void notify(ServerMessage message) {
                fail("Malformed JSON should not produce a server message");
            }

            @Override
            public void onError(Throwable error) {
                receivedError.set(error);
            }
        };

        WebSocketCommunicator communicator = new WebSocketCommunicator(8080, observer);
        communicator.handleText("{");

        assertNotNull(receivedError.get());
    }

    @Test
    void defaultOnErrorDoesNothing() {
        ServerMessageObserver observer = message -> {};

        assertDoesNotThrow(
                () -> observer.onError(new RuntimeException("test error"))
        );
    }
}