package client;

import java.util.*;

import model.*;
import chess.*;
import ui.*;
import websocket.messages.*;

public class Client implements NotificationHandler {
    private State state = State.SIGNEDOUT;
    private String auth = null;
    private GameData game = null;
    private ChessGame.TeamColor myColor = null;
    private final ServerFacade server;
    private final WebSocketFacade ws;

    public Client(String serverUrl) {
        server = new ServerFacade(serverUrl);
        ws = new WebSocketFacade(serverUrl, this);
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
        if (message instanceof Notification note) {
            System.out.println(note.getMessage());
        } else if (message instanceof ErrorMessage error) {
            System.out.println(error.getMessage());
        } else if (message instanceof LoadGame gameLoad) {
            game = gameLoad.getGame();
            new DrawChessBoard().drawBoard(game.game().getBoard(), myColor);
        }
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
                case "redraw" -> redraw();
                case "makemove" -> makeMove(parameters);
                case "showmoves" -> showMoves(parameters);
                case "leave" -> leave();
                case "resign" -> resign();
                case "quit" -> "quit";
                default -> help();
            };
        } catch (ResponseException e) {
            return e.getMessage();
        }
    }

    private String logIn(String... params) throws ResponseException {
        stateCheck(State.SIGNEDOUT);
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

    private String register(String... params) {
        stateCheck(State.SIGNEDOUT);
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

    private String logOut() {
        stateCheck(State.SIGNEDIN);
        server.logOut(auth);
        state = State.SIGNEDOUT;
        auth = "";
        return "Logged out";
    }

    private String clear() {
        server.clear();
        return "Database cleared";
    }

    private String createGame(String... params) {
        if (params.length < 1) {
            throw new ResponseException("Expected: <game name>");
        }
        stateCheck(State.SIGNEDIN);
        String gameName = params[0];
        CreateGameResult result = server.createGame(auth, new CreateGameInput(gameName));
        return gameName + " has GameId " + result.gameID();
    }

    private String playGame(String... params) {
        if (params.length < 2) {
            throw new ResponseException("Expected: <gameId> [WHITE|BLACK]");
        }
        stateCheck(State.SIGNEDIN);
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
        ws.connect(auth, gameId);
        state = State.INGAME;
        game = findGame(gameId);
        myColor = color;
        new DrawChessBoard().drawBoard(game.game().getBoard(), myColor);
        return game.gameName() + " joined as " + color_string;
    }

    private String observeGame(String... params) {
        if (params.length < 1) {
            throw new ResponseException("Expected: <gameID>");
        }
        stateCheck(State.SIGNEDIN);
        int gameId;
        try {
            gameId = Integer.parseInt(params[0]);
        } catch (Exception e) {
            throw new ResponseException("gameID must be a valid integer");
        }
        if (gameId < 1) {
            throw new ResponseException("gameID must be greater than 0");
        }
        game = findGame(gameId);
        myColor = ChessGame.TeamColor.WHITE;
        //new DrawChessBoard().drawBoard(game.game().getBoard(), myColor);
        ws.connect(auth, gameId);
        state = State.INGAME;
        return game.gameName() + " joined as observer";
    }

    private String listGames() {
        stateCheck(State.SIGNEDIN);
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

    private GameData findGame(int gameID) {
        ArrayList<GameData> games = server.listGames(auth);
        for (GameData g : games) {
            if (g.gameID() == gameID) {
                return g;
            }
        }
        throw new ResponseException("Game not found");
    }

    private String redraw() {
        stateCheck(State.INGAME);
        new DrawChessBoard().drawBoard(game.game().getBoard(), myColor);
        return "Current Game";
    }

    private Map<Character, Integer> rowSwitch = Map.of(
            'a', 1,
            'b', 2,
            'c', 3,
            'd', 4,
            'e', 5,
            'f', 6,
            'g', 7,
            'h', 8
    );

    private Map<String, ChessPiece.PieceType> promotePiece = Map.of(
            "KNIGHT", ChessPiece.PieceType.KNIGHT,
            "QUEEN", ChessPiece.PieceType.QUEEN,
            "BISHOP", ChessPiece.PieceType.BISHOP,
            "ROOK", ChessPiece.PieceType.ROOK
    );

    private String makeMove(String... params) {
        if (params.length < 2) {
            throw new ResponseException("Expected: <start position> <end position>");
        }
        for (String p : params) {
            if (p.length() != 2) {
                throw new ResponseException("Please write the position as a1, h5, etc");
            }
        }
        stateCheck(State.INGAME);

        ChessPosition start = new ChessPosition(params[0].charAt(1) - '0', rowSwitch.get(params[0].charAt(0)));
        ChessPosition end = new ChessPosition(params[1].charAt(1) - '0', rowSwitch.get(params[1].charAt(0)));

        if (!game.game().getBoard().validSpot(start) || !game.game().getBoard().validSpot(end)) {
            throw new ResponseException("Start and end position must be on the board!");
        }

        ChessPiece.PieceType type = null;
        if (myColor == ChessGame.TeamColor.WHITE && end.getRow() == 8 &&
                game.game().getBoard().getPiece(start).getPieceType() == ChessPiece.PieceType.PAWN) {
            System.out.println("Promtion Piece Type:");
            Scanner scanner = new Scanner(System.in);
            while (true) {
                System.out.println("\n>>>");
                String pieceType = scanner.nextLine();
                type = promotePiece.get(pieceType.toUpperCase());
                if (type != null) {
                    break;
                }
                System.out.println("Expected: [QUEEN|ROOK|BISHOP|KNIGHT]");
            }
        }
        if (game.game().getGameState()) {
            throw new ResponseException("The game is over. No more moves can be made");
        }
        if (!game.game().getBoard().getPiece(start).getTeamColor().equals(myColor)) {
            throw new ResponseException("You can't make a move for your opponent");
        }
        ChessMove move = new ChessMove(start, end, type);
        ArrayList<ChessMove> possibleMoves = new ArrayList<>(game.game().validMoves(start));
        if (!possibleMoves.contains(move)) {
            throw new ResponseException("Invalid Move");
        }
        ws.makeMove(auth, game.gameID(), move);
        game = findGame(game.gameID());
        new DrawChessBoard().drawBoard(game.game().getBoard(), myColor);
        return "Move made!";
    }

    private String showMoves(String... params) {
        if (params.length < 1) {
            throw new ResponseException("Expected: <piece position>");
        }
        stateCheck(State.INGAME);
        ChessPosition pieceSpot = new ChessPosition(params[0].charAt(1) - '0', rowSwitch.get(params[0].charAt(0)));
        Collection<ChessMove> possMove = game.game().validMoves(pieceSpot);
        ArrayList<ChessMove> possibleMoves = (possMove == null) ? new ArrayList<>() : new ArrayList<>(possMove);
        new DrawChessBoard().drawMoves(game.game().getBoard(), myColor, possibleMoves);
        return "Valid moves for this piece";
    }

    private String leave() {
        stateCheck(State.INGAME);
        state = State.SIGNEDIN;
        ws.leave(auth, game.gameID());
        return "Game left";
    }

    private String resign() {
        stateCheck(State.INGAME);
        System.out.println("Do you really want to resign? y/n");
        Scanner scanner = new Scanner(System.in);
        while (true) {
            System.out.println("\n>>>");
            String ans = scanner.nextLine();
            if (ans.equals("y") || ans.equals("Y")) {
                ws.resign(auth, game.gameID());
                return "Resigned";
            } else if (ans.equals("n") || ans.equals("N")) {
                return "Okay!";
            }
            System.out.println("Expected: [y|n]");
        }
    }

    private String help() {
        if (state == State.SIGNEDIN) {
            return """
                    - list
                    - createGame <game name>
                    - play <gameID> [WHITE|BLACK]
                    - observe <gameID>
                    - clear
                    - logout
                    - quit""";
        } else if (state == State.INGAME) {
            return """
                    - redraw
                    - makemove <start position> <end position>
                    - showmoves <piece position>
                    - leave
                    - resign
                    """;
        }
        return """
                - register <username> <password> <email>
                - login <username> <password>
                - clear""";
    }

    private Boolean stateCheck(State wantedState) {
        if (state == wantedState) {
            //in:in,out:out,game:game
            return true;
        } else if (wantedState == State.SIGNEDOUT) {
            throw new ResponseException("Already signed in");
        } else if (wantedState == State.SIGNEDIN) {
            if (state == State.INGAME) {
                //in:game
                throw new ResponseException("Action not available while in game");
            } else {
                //in:out
                throw new ResponseException("Already signed in");
            }
        } else {
            if (state == State.SIGNEDOUT) {
                throw new ResponseException("Not signed in");
            } else {
                throw new ResponseException("Not in game");
            }
        }
    }
}
