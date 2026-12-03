package websocket.messages;

public class Notification extends ServerMessage {
    private final String message;

    public Notification(ServerMessage.ServerMessageType type, String message) {
        super(type);
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
