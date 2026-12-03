package server.websocket;

import com.google.gson.Gson;
import model.*;
import dataaccess.*;
import service.EventObserver;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import websocket.messages.*;

import java.io.IOException;

public class WebsocketHandler implements EventObserver, WsConnectHandler, WsMessageHandler, WsCloseHandler {

    private final ConnectionManager connections;
    private final DataAccess database;

    public WebsocketHandler(ConnectionManager connections, DataAccess database) {
        this.connections = connections;
        this.database = database;
    }

    @Override
    public void handleConnect(WsConnectContext ctx) {
        System.out.println("Websocket connected");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(WsMessageContext ctx) {

    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");
        leave(new SessionConnection(ctx.session));
    }

    private void join(String authToken, int gameID, Connection connection) {
        connections.add(connection, gameID, authToken);
        try {
            UserData user = database.verifyUser(authToken);
            if (user != null) {
                var message = String.format("% has joined", user.username());
                var serverMessage = new Notification(message);
                connections.broadcastAll(connection, gameID, serverMessage);
            } else {
                sendError(connection, "Error: user not found");
            }
        } catch (DataAccessException e) {
            sendError(connection, "Error: database error");
        }
    }

    private void makeMove() {

    }

    private void resign() {

    }

    private void leave(Connection connection) {

    }

    private void sendError(Connection conn, String error) {
        var serverMessage = new Error(error);
        try {
            conn.send(new Gson().toJson(serverMessage));
        } catch (IOException e) {
            connections.remove(conn);
        }
    }

    @Override
    public void playerJoined(GameData game) {

    }

    @Override
    public void moveMade(GameData game) {

    }

    @Override
    public void playerLeft(GameData game) {

    }

    @Override
    public void playerresigned(GameData game) {

    }
}
