package client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Scanner;

import com.google.gson.Gson;
import model.*;
import chess.*;
import ui.*;
import websocket.messages.ServerMessage;

public class Client implements NotificationHandler {
    private Boolean signedIn = false;
    private State state = State.SIGNEDOUT;
    private String auth = null;
    private final ServerFacade server;

    public Client(String serverUrl) {
        server = new ServerFacade(serverUrl);
    }

    private enum State {
        SIGNEDOUT,
        SIGNEDIN,
        INGAME
    }

    public void run() {
        System.out.println("Welcome to chess! Sign in or Register to start");
        System.out.println(help());

        Scanner scanner = new Scanner(System.in);
        var result = "";
        while (!result.equals("quit")) {
            System.out.println("\n>>>");
            String line = scanner.nextLine();
            try {
                result = eval(line);
                System.out.print(result);
            } catch (Throwable e) {
                var msg = e.toString();
                System.out.print(msg);
            }
        }
    }

    @Override
    public void notify(ServerMessage message) {
        System.out.println(message.getMessage());
    }

    private String eval(String input) {
        try {
            String[] keywords = input.toLowerCase().split(" ");
            String command = (keywords.length > 0) ? keywords[0] : "help";
            String[] parameters = Arrays.copyOfRange(keywords, 1, keywords.length);
            return switch (command) {
                case "login" -> logIn(parameters);
                case "register" -> register(parameters);
                case "logout" -> logOut();
                case "list" -> listGames();
                case "creategame" -> createGame(parameters);
                case "play" -> playGame(parameters);
                case "observe" -> observeGame(parameters);
                case "clear" -> clear();
                case "redraw" -> redraw();
                case "leave" -> leave();
                case "makemove" -> makeMove();
                case "resign" -> resign();
                case "showmoves" -> showMoves();
                case "quit" -> "quit";
                default -> help();
            };
        } catch (ResponseException e) {
            return e.getMessage();
        }
    }

    private String logIn(String... params) throws ResponseException {
        if (state == State.SIGNEDOUT) {
            if (params.length < 2) {
                throw new ResponseException("Expected: <username> <password>");
            }
            String username = params[0];
            String password = params[1];
            LoginResult result = server.logIn(new LoginInput(username, password));
            auth = result.authToken();
            state = State.SIGNEDIN;
            return "Logged in as " + username;
        }
        throw new ResponseException("Already logged in");
    }

    private String register(String... params) {
        if (state == State.SIGNEDOUT) {
            if (params.length < 3) {
                throw new ResponseException("Expected: <username> <password> <email>");
            }
            String username = params[0];
            String password = params[1];
            String email = params[2];
            RegisterUserResult result = server.register(new RegisterUserInput(username, password, email));
            auth = result.authToken();
            state = State.SIGNEDIN;
            return "Registered and logged in as " + username;
        }
        throw new ResponseException("Already logged in");
    }

    private String logOut() {
        if (state == state.SIGNEDIN) {
            server.logOut(auth);
            state = State.SIGNEDOUT;
            auth = "";
            return "Logged out";
        }
        throw new ResponseException("Not signed in");
    }

    private String clear() {
        server.clear();
        return "Database cleared";
    }

    private String createGame(String... params) {
        if (params.length < 1) {
            throw new ResponseException("Expected: <game name>");
        }
        if (state == state.SIGNEDIN) {
            String gameName = params[0];
            CreateGameResult result = server.createGame(auth, new CreateGameInput(gameName));
            return gameName + " has GameId " + result.gameID();
        }
        throw new ResponseException("Not signed in");
    }

    private String playGame(String... params) {
        if (params.length < 2) {
            throw new ResponseException("Expected: <gameId> [WHITE|BLACK]");
        }
        if (state == State.SIGNEDIN) {
            int gameId;
            try {
                gameId = Integer.parseInt(params[0]);
            } catch (Exception e) {
                throw new ResponseException("gameID must be a valid integer");
            }
            if (gameId < 1) {
                throw new ResponseException("gameID must be greater than 0");
            }

            String color_string = params[1].toUpperCase();
            ChessGame.TeamColor color;
            if (color_string.equals("BLACK")) {
                color = ChessGame.TeamColor.BLACK;
            } else if (color_string.equals("WHITE")) {
                color = ChessGame.TeamColor.WHITE;
            } else {
                throw new ResponseException("Expected [WHITE|BLACK]");
            }
            server.joinGame(auth, new JoinGameInput(gameId, color));
            state = State.INGAME;
            GameData game = findGame(gameId);
            new DrawChessBoard().drawBoard(game.game().getBoard(), color);
            return game.gameName() + " joined as " + color_string;
        }
        throw new ResponseException("Not signed in");
    }

    private String observeGame(String... params) {
        if (params.length < 1) {
            throw new ResponseException("Expected: <gameID>");
        }
        if (state == State.SIGNEDIN) {
            int gameId;
            try {
                gameId = Integer.parseInt(params[0]);
            } catch (Exception e) {
                throw new ResponseException("gameID must be a valid integer");
            }
            if (gameId < 1) {
                throw new ResponseException("gameID must be greater than 0");
            }
            GameData game = findGame(gameId);
            new DrawChessBoard().drawBoard(game.game().getBoard(), ChessGame.TeamColor.WHITE);
            state = State.INGAME;
            return game.gameName() + " joined as observer";
        }
        throw new ResponseException("Not signed in");
    }

    private String listGames() {
        if (state == State.SIGNEDIN) {
            ArrayList<GameData> games = server.listGames(auth);
            var result = new StringBuilder();
            for (GameData game : games) {
                String white;
                if (game.whiteUsername() != null) {
                    white = game.whiteUsername();
                } else {
                    white = "No Player";
                }

                String black;
                if (game.blackUsername() != null) {
                    black = game.blackUsername();
                } else {
                    black = "No Player";
                }

                String gameInfo = """
                        %d : %s
                        white: %s
                        black: %s
                        """.formatted(game.gameID(), game.gameName(), white, black);
                result.append(gameInfo);
            }
            return "Games:\n" + result;
        }
        throw new ResponseException("Not signed in");
    }

    private GameData findGame(int gameID) {
        ArrayList<GameData> games = server.listGames(auth);
        for (GameData game : games) {
            if (game.gameID() == gameID) {
                return game;
            }
        }
        throw new ResponseException("Game not found");
    }

    private String redraw() {
        return "Current Game";
    }

    private String leave() {
        return "Game left";
    }

    private String makeMove() {
        return "move made";
    }

    private String resign() {
        return "Resigned";
    }

    private String showMoves() {
        return "Show moved";
    }

    private String help() {
        if (state == state.SIGNEDIN) {
            return """
                    - list
                    - createGame <game name>
                    - play <gameID> [WHITE|BLACK]
                    - observe <gameID>
                    - clear
                    - logout
                    - quit""";
        } else if (state == state.INGAME) {
            return """
                    - redraw
                    - makemove <start position> <end position>
                    - showmove <piece position>
                    - leave
                    - resign
                    """;
        }
        return """
                - register <username> <password> <email>
                - login <username> <password>
                - clear""";
    }
}
