package service;

import model.*;
import chess.*;

public interface EventObserver {
    public void playerJoined(GameData game);

    public void moveMade(GameData game);

    public void playerLeft(GameData game);

    public void playerresigned(GameData game);
}
