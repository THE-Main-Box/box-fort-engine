package official.sketchbook.game.util.path;

import static official.sketchbook.game.util.path.AssetsPaths.SpriteSheetPath.ENTITY_SS_PATH;
import static official.sketchbook.game.util.path.AssetsPaths.SpriteSheetPath.TILE_SS_PATH;

public class GameAssetsPaths {
    public static final String MENU_FONT = "fonts/LiberationSans-Bold.ttf";

    //TODO:ADICIONAR AQUI AS PATHS DOS ASSETS USADOS NO JOGO
    public static class EntitiesAssetsPaths {
        public static final String PLAYER_SHEET_PATH = ENTITY_SS_PATH + "duck-sheet.png";
    }

    public static class TileAssetsPaths{
        public static final String ROCK_SHEET_PATH = TILE_SS_PATH + "rockGround_SS.png";
    }
}
