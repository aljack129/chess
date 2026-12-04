package ui;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

import static ui.EscapeSequences.*;

import chess.*;

public class DrawChessBoard {

    //Board dimensions
    private static final int BOARD_SIZE_IN_SQUARES = 10;

    public DrawChessBoard() {
    }

    public void drawBoard(ChessBoard board, ChessGame.TeamColor color) {
        var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        out.print(ERASE_SCREEN);

        drawHeadFoot(out, color);
        drawRows(out, color, board, null, null);
        drawHeadFoot(out, color);

        out.print(SET_BG_COLOR_BLACK);
        out.print(SET_TEXT_COLOR_WHITE);
    }

    public void drawMoves(ChessBoard board, ChessGame.TeamColor color, ArrayList<ChessMove> moves) {
        var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        out.print(ERASE_SCREEN);

        ArrayList<ChessPosition> possibleSpots = new ArrayList<>();
        ChessPosition start = null;
        if (moves.size() > 0) {
            for (ChessMove move : moves) {
                possibleSpots.add(move.getEndPosition());
            }
            start = moves.getFirst().getStartPosition();
        } else {
            possibleSpots = null;
        }

        drawHeadFoot(out, color);
        drawRows(out, color, board, start, possibleSpots);
        drawHeadFoot(out, color);

        out.print(SET_BG_COLOR_WHITE);
        out.print(SET_TEXT_COLOR_BLACK);
    }

    private static void drawHeadFoot(PrintStream out, ChessGame.TeamColor color) {
        String[] headers = {};
        if (color == ChessGame.TeamColor.BLACK) {
            headers = new String[]{"   ", "h", "g", "f", "e", "d", "c", "b", "a", EMPTY};
        } else if (color == ChessGame.TeamColor.WHITE) {
            headers = new String[]{"   ", "a", "b", "c", "d", "e", "f", "g", "h", EMPTY};
        }

        out.print(SET_BG_COLOR_BLACK);
        out.print(SET_TEXT_COLOR_WHITE);

        for (int boardCol = 0; boardCol < BOARD_SIZE_IN_SQUARES; boardCol++) {
            out.print(EMPTY);

            out.print(headers[boardCol]);

            out.print(EMPTY);
        }
        out.println();
    }

    private static void drawRows(PrintStream out, ChessGame.TeamColor color, ChessBoard board,
                                 ChessPosition start, ArrayList<ChessPosition> possibleMoves) {
        if (color == ChessGame.TeamColor.BLACK) {
            for (int boardRow = 1; boardRow <= 8; boardRow++) {
                drawRow(out, color, boardRow, board, start, possibleMoves);
            }
        } else {
            for (int boardRow = 8; boardRow >= 1; boardRow--) {
                drawRow(out, color, boardRow, board, start, possibleMoves);
            }
        }
    }

    private static void drawRow(PrintStream out, ChessGame.TeamColor color, Integer boardRow,
                                ChessBoard board, ChessPosition start,
                                ArrayList<ChessPosition> possibleMoves) {
        String rowNum = " " + boardRow.toString() + " ";
        drawLineOfRow(out, boardRow, color, rowNum, board, start, possibleMoves);
    }

    private static void drawLineOfRow(PrintStream out, int boardRow,
                                      ChessGame.TeamColor color, String rowNum,
                                      ChessBoard board, ChessPosition start,
                                      ArrayList<ChessPosition> possibleMoves) {
        setBlack(out);
        out.print(EMPTY);
        out.print(rowNum);
        out.print(EMPTY);

        ChessGame.TeamColor currColor;
        if (color == ChessGame.TeamColor.BLACK) {
            if (boardRow % 2 == 1) {
                currColor = ChessGame.TeamColor.WHITE;
            } else {
                currColor = ChessGame.TeamColor.BLACK;
            }
        } else {
            if (boardRow % 2 == 0) {
                currColor = ChessGame.TeamColor.WHITE;
            } else {
                currColor = ChessGame.TeamColor.BLACK;
            }
        }
        if (ChessGame.TeamColor.BLACK == color) {
            for (int colNum = 8; colNum >= 1; colNum--) {
                drawSquare(out, boardRow, colNum, rowNum, currColor, board, start, possibleMoves);
                currColor = changeColor(currColor);
            }
        } else {
            for (int colNum = 1; colNum <= 8; colNum++) {
                drawSquare(out, boardRow, colNum, rowNum, currColor, board, start, possibleMoves);
                currColor = changeColor(currColor);
            }
        }


        setBlack(out);
        out.print(EMPTY);
        out.print(rowNum);
        out.print(EMPTY);

        out.println();
    }

    private static void drawSquare(PrintStream out, int boardRow, int colNum,
                                   String rowNum, ChessGame.TeamColor currColor,
                                   ChessBoard board, ChessPosition start,
                                   ArrayList<ChessPosition> possibleMoves) {
        if (start != null && possibleMoves != null) {
            if (start.equals(new ChessPosition(boardRow, colNum))) {
                out.print(SET_BG_COLOR_YELLOW);
                out.print(SET_TEXT_COLOR_BLUE);
            } else if (possibleMoves.contains(new ChessPosition(boardRow, colNum))) {
                if (currColor == ChessGame.TeamColor.BLACK) {
                    out.print(SET_BG_COLOR_DARK_GREEN);
                    out.print(SET_TEXT_COLOR_BLUE);
                } else {
                    out.print(SET_BG_COLOR_GREEN);
                    out.print(SET_TEXT_COLOR_BLUE);
                }
            } else {
                if (currColor == ChessGame.TeamColor.BLACK) {
                    out.print(SET_BG_COLOR_BLACK);
                    out.print(SET_TEXT_COLOR_BLUE);
                } else {
                    out.print(SET_BG_COLOR_WHITE);
                    out.print(SET_TEXT_COLOR_BLUE);
                }
            }
        } else {
            if (currColor == ChessGame.TeamColor.BLACK) {
                out.print(SET_BG_COLOR_BLACK);
                out.print(SET_TEXT_COLOR_BLUE);
            } else {
                out.print(SET_BG_COLOR_WHITE);
                out.print(SET_TEXT_COLOR_BLUE);
            }
        }


        out.print(EMPTY);
        ChessPiece piece = board.getPiece(new ChessPosition(boardRow, colNum));
        if (!rowNum.equals(EMPTY) && piece != null) {
            out.print(piece);
        } else {
            out.print(EMPTY);
        }
        out.print(EMPTY);
    }

    private static ChessGame.TeamColor changeColor(ChessGame.TeamColor color) {
        if (color == ChessGame.TeamColor.BLACK) {
            return ChessGame.TeamColor.WHITE;
        } else {
            return ChessGame.TeamColor.BLACK;
        }
    }

    private static void setBlack(PrintStream out) {
        out.print(SET_BG_COLOR_BLACK);
        out.print(SET_TEXT_COLOR_WHITE);
    }
}
