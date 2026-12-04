package server.websocket;

import com.google.gson.Gson;
import chess.*;
import model.*;
import dataaccess.*;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsCloseHandler;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsConnectHandler;
import io.javalin.websocket.WsMessageContext;
import io.javalin.websocket.WsMessageHandler;
import websocket.commands.UserGameCommand;
import websocket.messages.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Map;

public class WebsocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {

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
        UserGameCommand command = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        var connection = new SessionConnection(ctx.session);
        switch (command.getCommandType()) {
            case CONNECT -> join(command, connection);
            case MAKE_MOVE -> makeMove(connection, command);
            case RESIGN -> resign(connection, command);
            case LEAVE -> leave(connection, command);
        }
    }

    @Override
    public void handleClose(WsCloseContext ctx) {
        System.out.println("Websocket closed");
        String auth = connections.remove(new SessionConnection(ctx.session));
    }

    private void join(UserGameCommand command, Connection connection) {
        connections.add(connection, command.getGameID(), command.getAuthToken());
        try {
            UserData user = database.verifyUser(command.getAuthToken());
            if (user == null) {
                sendError(connection, "Error: user not found");
                return;
            }
            GameData game = database.findGame(command.getGameID());
            if (game == null) {
                sendError(connection, "Error: user not found");
                return;
            }

            var loadMessage = new LoadGame(game);
            try {
                connection.send(new Gson().toJson(loadMessage));
            } catch (IOException e) {
                connections.remove(connection);
            }

            var message = String.format("%s has joined", user.username());
            var serverMessage = new Notification(message);
            connections.broadcastAll(connection, command.getGameID(), serverMessage);
        } catch (DataAccessException e) {
            sendError(connection, "Error: database error");
        }
    }

    private void makeMove(Connection connection, UserGameCommand command) {
        try {
            UserData user = database.verifyUser(command.getAuthToken());
            if (user == null) {
                sendError(connection, "Error: user data not found");
                return;
            }
            GameData gameInfo = database.findGame(command.getGameID());
            if (gameInfo == null) {
                sendError(connection, "Error: game data not found");
                return;
            }
            ChessGame game = gameInfo.game();
            if (game.getGameState()) {
                sendError(connection, "Game is over! No more moves can be made");
                return;
            }
            ChessMove move = command.getChessMove();
            try {
                ChessGame.TeamColor other = null;
                if (user.username().equals(gameInfo.whiteUsername())) {
                    other = ChessGame.TeamColor.BLACK;
                } else if (user.username().equals(gameInfo.blackUsername())) {
                    other = ChessGame.TeamColor.WHITE;
                } else {
                    sendError(connection, "Error: not player in game");
                    return;
                }

                if (game.getBoard().getPiece(move.getStartPosition()).getTeamColor().equals(other)) {
                    sendError(connection, "Error: You can't make a move for the other team");
                    return;
                }
                game.makeMove(move);
                database.updateGame(gameInfo);

                var loadMessage = new LoadGame(gameInfo);
                connections.broadcastAll(connection, gameInfo.gameID(), loadMessage);

                Map<Integer, Character> RowSwitch = Map.of(
                        1, 'a',
                        2, 'b',
                        3, 'c',
                        4, 'd',
                        5, 'e',
                        6, 'f',
                        7, 'g',
                        8, 'h'
                );
                var message = String.format("%s moved %s%d to %s%d",
                        user.username(),
                        move.getStartPosition().getRow(),
                        RowSwitch.get(move.getStartPosition().getColumn()),
                        move.getEndPosition().getRow(),
                        RowSwitch.get(move.getEndPosition().getColumn()));
                var serverMessage = new Notification(message);
                connections.broadcastAll(connection, command.getGameID(), serverMessage);

                if (game.isInCheckmate(other) || game.isInStalemate(other)) {
                    String end = "Game Over! Good Game!";
                    game.setGameOver();
                    database.updateGame(gameInfo);
                    var endMessage = new Notification(end);
                    connections.broadcastAll(connection, command.getGameID(), endMessage);
                    sendNote(connection, "Game Over! Good Game!");
                } else if (game.isInCheck(other)) {
                    var checkMessage = new Notification("In Check!");
                    connections.broadcastAll(connection, command.getGameID(), checkMessage);
                }

            } catch (InvalidMoveException e) {
                sendError(connection, "Error: Invalid Move or Game Over or not your turn");
            }

        } catch (DataAccessException x) {
            sendError(connection, "Error: database error");
        }

    }

    private void resign(Connection connection, UserGameCommand command) {
        String auth = command.getAuthToken();
        try {
            if (auth == null) {
                sendError(connection, "Error: connection error");
                return;
            }
            UserData user = database.verifyUser(auth);
            if (user == null) {
                sendError(connection, "Error: user data not found");
                return;
            }

            GameData game = database.findGame(command.getGameID());
            if (game == null) {
                sendError(connection, "Error: game data not found");
                return;
            }
            if (game.game().getGameState()) {
                sendError(connection, "Error: game already over");
                return;
            }
            if (!user.username().equals(game.whiteUsername()) && !user.username().equals(game.blackUsername())) {
                sendError(connection, "Error: not player in game");
                return;
            }

            game.game().setGameOver();
            database.updateGame(game);

            var message = String.format("%s has resigned", user.username());
            var serverMessage = new Notification(message);
            connections.broadcastAll(connection, game.gameID(), serverMessage);
            sendNote(connection, message);

        } catch (DataAccessException e) {
            sendError(connection, "Error: database error");
        }
    }

    private void leave(Connection connection, UserGameCommand command) {
        String auth = connections.remove(connection);
        try {
            if (auth == null) {
                sendError(connection, "Error: connection error");
                return;
            }
            UserData user = database.verifyUser(auth);
            if (user == null) {
                sendError(connection, "Error: user data not found");
                return;
            }

            GameData game = database.findGame(command.getGameID());
            if (game == null) {
                sendError(connection, "Error: game data not found");
                return;
            }

            if (user.username().equals(game.whiteUsername()) || user.username().equals(game.blackUsername())) {
                game = game.removeUser(user);
                database.updateGame(game);
            }

            var message = String.format("%s has left", user.username());
            var serverMessage = new Notification(message);
            connections.broadcastAll(connection, game.gameID(), serverMessage);

        } catch (DataAccessException e) {
            sendError(connection, "Error: database error");
        }
    }

    private void sendNote(Connection conn, String notification) {
        var serverMessage = new Notification(notification);
        try {
            conn.send(new Gson().toJson(serverMessage));
        } catch (IOException e) {
            connections.remove(conn);
        }
    }

    private void sendError(Connection conn, String error) {
        var serverMessage = new ErrorMessage(error);
        try {
            conn.send(new Gson().toJson(serverMessage));
        } catch (IOException e) {
            connections.remove(conn);
        }
    }

}
