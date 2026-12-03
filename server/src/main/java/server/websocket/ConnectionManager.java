package server.websocket;

import com.google.gson.Gson;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final Map<Connection, List<Object>> users = new ConcurrentHashMap<>();

    public void add(Connection connection, Integer gameID, String authToken) {
        List<Object> userInfo = new ArrayList<>();
        userInfo.add(gameID);
        userInfo.add(authToken);
        users.put(connection, userInfo);
    }

    public String remove(Connection connection) {
        List<Object> userInfo = users.get(connection);
        users.remove(connection);
        if (userInfo != null) {
            return userInfo.get(1).toString();
        } else {
            return null;
        }
    }

    public void broadcastAll(ServerMessage message) {
        broadcastAll(null, message);
    }

    public void broadcastAll(Integer gameID, ServerMessage message) {
        String msg = new Gson().toJson(message);
        for (Connection connection : users.keySet()) {
            if (users.get(connection).get(0) != gameID && gameID != null) {
                continue;
            }
            if (!connection.isOpen()) {
                users.remove(connection);
                continue;
            }
            try {
                connection.send(msg);
            } catch (IOException ex) {
                users.remove(connection);
            }
        }
    }
}
