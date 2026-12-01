package levelGenerators.project4;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Random;

import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioTimer;

public class LevelGenerator implements MarioLevelGenerator {
    private final int GROUND_HEIGHT_FROM_BOTTOM = 5;

    private final String saveFilepath = "levels/project4/";
    private Random rand;

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        this.rand = new Random();
        final int GROUND_Y = model.getHeight() - GROUND_HEIGHT_FROM_BOTTOM;
        final int BOTTOM_Y = model.getHeight() - 1;
        model.clearMap();

        // Basic solid ground across entire level
        buildBlock(model, 0, BOTTOM_Y, GROUND_HEIGHT_FROM_BOTTOM, model.getWidth());

        // Shallow hole
        clearHole(model, 10, GROUND_Y, 6, 3);

        // Deep hole
        clearHoleToBottom(model, 20, GROUND_Y,3);

        // Ramp up
        buildRampUp(model, 30, GROUND_Y, 5);

        // Ramp down
        buildRampDown(model, 40, GROUND_Y, 5);

        saveLevel(model);
        return model.getMap();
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

    private void clearHole(MarioLevelModel model, int x, int y, int width, int depth) {
        model.setRectangle(x, y, width, depth, MarioLevelModel.EMPTY);
    }

    private void clearHoleToBottom(MarioLevelModel model, int x, int y, int width) {
        clearHole(model, x, y, width, model.getHeight() - y);
    }

    private void placePipe(MarioLevelModel model, int x, int y, int height) {
        model.setRectangle(x, y - height + 1, 2, height, MarioLevelModel.PIPE);
    }

    private void placeEnemy(MarioLevelModel model, int x, int y, char enemyType) {
        model.setBlock(x, y, enemyType);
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



    private void saveLevel(MarioLevelModel model) {
        Path directory = Paths.get(saveFilepath);
        try {
            Files.createDirectories(directory);
            int levelNumber = 1;
            while (true) {
                Path filename = directory.resolve("lvl-" + levelNumber + ".txt");
                try {
                    Files.write(filename, model.getMap().getBytes(StandardCharsets.UTF_8),
                            StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                    return;
                } catch (FileAlreadyExistsException e) {
                    levelNumber++;
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save level in " + directory, e);
        }
    }

    @Override
    public String getGeneratorName() {
        return "CellularAutomataLevelGenerator";
    }
}
