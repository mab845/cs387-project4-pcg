package levelGenerators.project4;

import java.util.Random;

import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioTimer;

public class LevelGenerator implements MarioLevelGenerator {

    private Random rand;

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        this.rand = new Random();
        model.clearMap();

        // Generate here

        return model.getMap();
    }

    // Returns enemy of any type
    private char generateRandomEnemy() {
        char[] walking = MarioLevelModel.getEnemyCharacters(false);
        char[] flying = MarioLevelModel.getEnemyCharacters(true);
    
        char[] enemies = new char[walking.length + flying.length];
    
        System.arraycopy(walking, 0, enemies, 0, walking.length);
        System.arraycopy(flying, 0, enemies, walking.length, flying.length);
    
        return enemies[rand.nextInt(enemies.length)];
    }
    
    // Returns enemy of a specific type (true for winged, false for walking)
    private char generateRandomEnemy(boolean winged) {
        char[] enemies = MarioLevelModel.getEnemyCharacters(winged);
        return enemies[rand.nextInt(enemies.length)];
    }

    private void placePipe(MarioLevelModel model, int x, int y, int height) {
        model.setRectangle(x, y - height + 1, 2, height, MarioLevelModel.PIPE);
    }

    private void placeEnemy(MarioLevelModel model, int x, int y, char enemyType) {
        model.setBlock(x, y, enemyType);
    }

    // Builds a solid rectangle of ground at the given x,y position extending right and up the given width/height
    private void buildBlock(MarioLevelModel model, int x, int y, int height, int width) {
        model.setRectangle(x, y-height+1, width, height, MarioLevelModel.GROUND);
    }

    // Builds a ramp up from the given x,y position with the given width/height
    private void buildRampUp(MarioLevelModel model, int x, int y, int width) {
        for (int i = 0; i < width; i++) {
            buildBlock(model, x + i, y, i + 1, 1);
        }
    }

    // Builds a ramp down from above the given x,y position with the given width/height
    private void buildRampDown(MarioLevelModel model, int x, int y, int width) {
        for (int i = 0; i < width; i++) {
            buildBlock(model, x + i, y, width - i, 1);
        }
    }

    @Override
    public String getGeneratorName() {
        return "CellularAutomataLevelGenerator";
    }
}
