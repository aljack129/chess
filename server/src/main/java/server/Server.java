package server;

import chess.*;
import com.google.gson.Gson;
import dataaccess.*;
import dataaccess.sql.SQLDataAccess;
import io.javalin.*;
import io.javalin.http.Context;
import io.javalin.websocket.*;
import model.*;
import service.*;

import java.util.ArrayList;


import java.util.Map;

public class Server {

    private final Javalin javalin;
    private Services services;

    public Server() {
        try {
            services = new Services(new SQLDataAccess());
        } catch (DataAccessException e) {
            System.out.print("Database not built");
        }

        javalin = Javalin.create(config -> config.staticFiles.add("web"));

        // Register your endpoints and exception handlers here.
        javalin.post("/user", ctx -> register(ctx));
        javalin.delete("/db", ctx -> clear(ctx));
        javalin.post("/session", ctx -> logIn(ctx));
        javalin.delete("/session", ctx -> logOut(ctx));
        javalin.get("/game", ctx -> listGames(ctx));
        javalin.post("/game", ctx -> createGame(ctx));
        javalin.put("/game", ctx -> joinGame(ctx));
        javalin.ws("/ws", ws -> {
            ws.onConnect(ctx -> {
                ctx.enableAutomaticPings();
                System.out.println("WebSocket connected");
            });
            ws.onMessage(ctx -> getWsMessageHandler(ctx));
            ws.onClose(ctx -> System.out.println("WebSocket closed"));
        });

    }


    private void getWsMessageHandler(WsMessageContext ctx) {
        var response = Map.of("response", ctx.message());
        ctx.send(new Gson().toJson(response));
    }

    private void register(Context ctx) {
        try {
            String json = ctx.body();
            Gson gson = new Gson();
            RegisterUserInput input = null;
            try {
                input = gson.fromJson(json, RegisterUserInput.class);
            } catch (Exception e) {
                ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
                return;
            }

            if (input.username() == null || input.password() == null || input.email() == null) {
                ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
                return;
            }
            try {
                RegisterUserResult result = services.registerUser(input);
                ctx.status(200).result(gson.toJson(result));
            } catch (DataAccessException d) {
                ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data not found")));
            }
        } catch (AlreadyTakenException e) {
            ctx.status(403).result(new Gson().toJson(Map.of("message", "Error: already taken")));
        }
    }

    private void clear(Context ctx) {
        try {
            services.clear();
            ctx.status(200);
        } catch (DataAccessException e) {
            ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data not found")));
        }
    }

    private void logIn(Context ctx) {
        String json = ctx.body();
        Gson gson = new Gson();
        LoginInput input = null;
        try {
            input = gson.fromJson(json, LoginInput.class);
        } catch (Exception e) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
            return;
        }

        if (input.username() == null || input.password() == null) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
            return;
        }

        try {
            LoginResult result = services.loginUser(input);
            ctx.status(200).result(gson.toJson(result));

        } catch (UnauthorizedException e) {
            ctx.status(401).result(new Gson().toJson(Map.of("message", "Error: unauthorized")));

        } catch (NotFoundException e) {
            ctx.status(401).result(new Gson().toJson(Map.of("message", "Error: bad request")));

        } catch (DataAccessException e) {
            ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data access")));
        }
    }

    private void logOut(Context ctx) {
        try {
            services.logoutUser(ctx.header("authorization"));
            ctx.status(200);
        } catch (UnauthorizedException e) {
            ctx.status(401).result(new Gson().toJson(Map.of("message", "Error: unauthorized")));
        } catch (DataAccessException e) {
            ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data access")));
        }
    }

    private void listGames(Context ctx) {
        try {
            ArrayList<GameData> gameList = services.listGames(ctx.header("authorization"));

            ctx.result(new Gson().toJson(Map.of("games", gameList)));
        } catch (UnauthorizedException e) {
            ctx.status(401).result(new Gson().toJson(Map.of("message", "Error: unauthorized")));
        } catch (DataAccessException d) {
            ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data access")));
        }
    }

    private void createGame(Context ctx) {

        String json = ctx.body();
        Gson gson = new Gson();
        CreateGameInput input = null;
        try {
            input = gson.fromJson(json, CreateGameInput.class);
        } catch (Exception e) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
            return;
        }

        if (input.gameName() == null) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
            return;
        }

        try {
            CreateGameResult result = services.createGame(ctx.header("authorization"), input);
            ctx.result(gson.toJson(result));
        } catch (UnauthorizedException e) {
            ctx.status(401).result(new Gson().toJson(Map.of("message", "Error: unauthorized")));
        } catch (DataAccessException e) {
            ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data access")));
        }
    }

    private void joinGame(Context ctx) {

        String json = ctx.body();
        Gson gson = new Gson();
        JoinGameInput input = null;
        try {
            input = gson.fromJson(json, JoinGameInput.class);
        } catch (Exception e) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
            return;
        }

        if (input == null || input.playerColor() == null) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
            return;
        }

        try {
            services.joinGame(ctx.header("authorization"), input);
            ctx.status(200);
        } catch (AlreadyTakenException e) {
            ctx.status(403).result(new Gson().toJson(Map.of("message", "Error: already taken")));
        } catch (NotFoundException e) {
            ctx.status(400).result(new Gson().toJson(Map.of("message", "Error: bad request")));
        } catch (UnauthorizedException e) {
            ctx.status(401).result(new Gson().toJson(Map.of("message", "Error: unauthorized")));
        } catch (DataAccessException e) {
            ctx.status(500).result(new Gson().toJson(Map.of("message", "Error: data access")));
        }
    }

    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
