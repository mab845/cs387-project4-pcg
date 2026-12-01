package levelGenerators.project4;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Random;

import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioTimer;

public class LevelGenerator implements MarioLevelGenerator {
    private final int GROUND_HEIGHT_FROM_BOTTOM = 5;
    private final int CHUNK_WIDTH = 10;
    private final int MAX_FEATURE_WIDTH = 3;
    private final int STARTING_AREA_WIDTH = 1;

    private final String saveFilepath = "levels/project4/";
    private Random rand;

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        this.rand = new Random();
        final int LEVEL_WIDTH = model.getWidth();
        final int LEVEL_HEIGHT = model.getHeight();
        final int GROUND_Y = model.getHeight() - GROUND_HEIGHT_FROM_BOTTOM;
        final int SURFACE_Y = GROUND_Y - 1;
        final int BOTTOM_Y = model.getHeight() - 1;

        final int TOTAL_CHUNKS = LEVEL_WIDTH / CHUNK_WIDTH;
        final int EXCESS_TILES = LEVEL_WIDTH - TOTAL_CHUNKS * CHUNK_WIDTH;
        model.clearMap();

        // Basic solid ground across entire level
        buildBlock(model, 0, BOTTOM_Y, GROUND_HEIGHT_FROM_BOTTOM, LEVEL_WIDTH);
        
        int chunkNum = STARTING_AREA_WIDTH;
        while (chunkNum < TOTAL_CHUNKS) {
            int chunksRemaining = TOTAL_CHUNKS - chunkNum;
            int featureChunkWidth = rand.nextInt(Math.min(chunksRemaining, MAX_FEATURE_WIDTH)) + 1; // Random width between 1-3 chunks, accounting for available space
            int featureTileWidth = featureChunkWidth * CHUNK_WIDTH;
            int chunkStartX = EXCESS_TILES + chunkNum * CHUNK_WIDTH;

            // Randomly decide what to place in this chunk
            int choice = rand.nextInt(5);
            switch (choice) {
                case 0:
                    // Shallow hole
                    clearHole(model, chunkStartX, GROUND_Y, 6, 3);
                    break;
                case 1:
                    // Deep hole
                    clearHoleToBottom(model, chunkStartX, GROUND_Y, 3);
                    break;
                case 2:
                    // Ramp up
                    buildRampUp(model, chunkStartX, SURFACE_Y, 4);
                    break;
                case 3:
                    // Ramp down
                    buildRampDown(model, chunkStartX, SURFACE_Y, 4);
                    break;
                case 4:
                    // Pipe with random height
                    int pipeHeight = rand.nextInt(3) + 2; // Height between 2 and 4
                    placePipe(model, chunkStartX, SURFACE_Y, pipeHeight);
                    break;
            }

            // Randomly place an enemy in this chunk
            if (rand.nextDouble() < 0.8) { // 80% chance to place an enemy
                ArrayList<int[]> freeTiles = findEmptySurfaceTiles(model, chunkStartX, 0, chunkStartX + featureTileWidth, LEVEL_HEIGHT);
                int[] coord = freeTiles.get(rand.nextInt(freeTiles.size()));
                int enemyX = coord[0];
                int enemyY = coord[1];
                char enemyType = generateRandomEnemy();
                placeEnemy(model, enemyX, enemyY, enemyType);
            }

            chunkNum += featureChunkWidth;
        }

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

    


    private ArrayList<int[]> findEmptyTiles(MarioLevelModel model, int x1, int y1, int x2, int y2) {
        ArrayList<int[]> results = new ArrayList<int[]>();
        for (int i = x1; i <= x2; i++) {
            for (int j = y1; j <= y2; j++) {
                if (i < 0 || i >= model.getWidth() || j < 0 || j >= model.getHeight()) continue; // bounds check

                if (model.getBlock(i, j) == MarioLevelModel.EMPTY) {
                    results.add(new int[] {i, j});
                }
            }
        }
        return results;
    }

    private ArrayList<int[]> findEmptySurfaceTiles(MarioLevelModel model, int x1, int y1, int x2, int y2) {
        ArrayList<int[]> results = new ArrayList<int[]>();
        for (int i = x1; i <= x2; i++) {
            for (int j = y1; j <= y2; j++) {
                if (i < 0 || i >= model.getWidth() || j < 0 || j >= model.getHeight()-1) continue; // bounds check

                if (model.getBlock(i, j) == MarioLevelModel.EMPTY && isNonSpecialTile(model.getBlock(i, j+1))) {
                    results.add(new int[] {i, j});
                }
            }
        }
        return results;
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




    private boolean isNonSpecialTile(char tile) {
        for (char solidTile : MarioLevelModel.getBlockNonSpecialTiles()) {
            if (solidTile == tile) {
                return true;
            }
        }
        return false;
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
