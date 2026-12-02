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

import engine.core.MarioGame;
import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioResult;
import engine.core.MarioTimer;
import engine.helper.GameStatus;

public class LevelGenerator implements MarioLevelGenerator {
    private final int GROUND_HEIGHT_FROM_BOTTOM = 5;
    private final int CHUNK_WIDTH = 10;
    private final int MAX_FEATURE_WIDTH = 3;
    private final int STARTING_AREA_CHUNK_WIDTH = 1;

    private final String saveFilepath = "levels/HMJ/";
    private Random rand;

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        this.rand = new Random();
        int generationNumber = 0;

        final int LEVEL_WIDTH = model.getWidth();
        final int LEVEL_HEIGHT = model.getHeight();
        final int GROUND_Y = model.getHeight() - GROUND_HEIGHT_FROM_BOTTOM;
        final int SURFACE_Y = GROUND_Y - 1;
        final int BOTTOM_Y = model.getHeight() - 1;

        final int TOTAL_CHUNKS = LEVEL_WIDTH / CHUNK_WIDTH;
        final int EXCESS_TILES = LEVEL_WIDTH - TOTAL_CHUNKS * CHUNK_WIDTH;

        do {
            model.clearMap();

            // Basic solid ground across entire level
            buildBlock(model, 0, BOTTOM_Y, GROUND_HEIGHT_FROM_BOTTOM, LEVEL_WIDTH);
            
            int chunkNum = STARTING_AREA_CHUNK_WIDTH;
            while (chunkNum < TOTAL_CHUNKS) {
                int chunksRemaining = TOTAL_CHUNKS - chunkNum;
                int featureChunkWidth = rand.nextInt(Math.min(chunksRemaining, MAX_FEATURE_WIDTH)) + 1; // Random width between 1-3 chunks, accounting for available space
                int featureTileWidth = featureChunkWidth * CHUNK_WIDTH;
                int chunkStartX = EXCESS_TILES + chunkNum * CHUNK_WIDTH;

                // Randomly decide what to place in this chunk
                int choice = rand.nextInt(8);
                switch (choice) {
                    case 0:
                        clearHole(model, chunkStartX, GROUND_Y, 6, 3);
                        break;
                    case 1:
                        clearHoleToBottom(model, chunkStartX, GROUND_Y, 3);
                        break;
                    case 2:
                        buildRampUp(model, chunkStartX, SURFACE_Y, 4);
                        break;
                    case 3:
                        buildRampDown(model, chunkStartX, SURFACE_Y, 4);
                        break;
                    case 4:
                        int pipeHeight = rand.nextInt(3) + 2;
                        placePipe(model, chunkStartX, SURFACE_Y, pipeHeight);
                        break;
                    case 5:
                        buildFloatingPlatform(model, chunkStartX + 2, SURFACE_Y - 3, Math.min(featureTileWidth - 4, 6));
                        break;
                    case 6:
                        buildQuestionCluster(model, chunkStartX + 2, SURFACE_Y - 3, 5);
                        break;
                    case 7:
                        placeCoinRow(model, chunkStartX + 2, SURFACE_Y - 2, 5);
                        break;
                }
                // Randomly place an enemy in this chunk
                if (rand.nextDouble() < 0.8) { // 80% chance to place an enemy
                    ArrayList<int[]> freeTiles = findEmptySurfaceTiles(model, chunkStartX, 0, chunkStartX + featureTileWidth, LEVEL_HEIGHT);
                    if (freeTiles.size() != 0) {
                        int[] coord = freeTiles.get(rand.nextInt(freeTiles.size()));
                        int enemyX = coord[0];
                        int enemyY = coord[1];
                        char enemyType = generateRandomEnemy();
                        placeEnemy(model, enemyX, enemyY, enemyType);
                    }
                }

                chunkNum += featureChunkWidth;
            }

            generationNumber++;
        } while (!testLevelForCompletion(generationNumber, model.getMap(), 3));

        saveLevel(model.getMap());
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

    // Builds a jumpable brick platform suspended above the ground
    private void buildFloatingPlatform(MarioLevelModel model, int x, int y, int width) {
        if (width < 2) return;
        model.setRectangle(x, y, width, 1, MarioLevelModel.NORMAL_BRICK);
        if (rand.nextDouble() < 0.5) {
            placeCoinRow(model, x, y - 1, width);
        }
    }

    // Places a row of bricks with bumpable question blocks mixed in
    private void buildQuestionCluster(MarioLevelModel model, int x, int y, int width) {
        for (int i = 0; i < width; i++) {
            char block = (i % 2 == 1)
                    ? (rand.nextDouble() < 0.3 ? MarioLevelModel.SPECIAL_QUESTION_BLOCK : MarioLevelModel.COIN_QUESTION_BLOCK)
                    : MarioLevelModel.NORMAL_BRICK;
            model.setBlock(x + i, y, block);
        }
    }

    private void placeCoinRow(MarioLevelModel model, int x, int y, int count) {
        model.setRectangle(x, y, count, 1, MarioLevelModel.COIN);
    }


    private boolean isNonSpecialTile(char tile) {
        for (char solidTile : MarioLevelModel.getBlockNonSpecialTiles()) {
            if (solidTile == tile) {
                return true;
            }
        }
        return false;
    }

    private boolean testLevelForCompletion(int generationNum, String level, int maxIterations) {
        long startTime = System.nanoTime();
        MarioGame game = new MarioGame();
        MarioResult result;
        for (int i = 0; i < maxIterations; i++) {
            result = game.runGame(new agents.robinBaumgarten.Agent(), level, 20, 0, false);
            if (result.getGameStatus() == GameStatus.WIN) {
                double durationSeconds = (System.nanoTime() - startTime) / 1_000_000_000.0;
                System.out.println("--- Generation " + generationNum+ " Pre-Save Test Results ---");
                System.out.printf("Level passed in %d attempt(s). Runtime: %.2f seconds%n", i + 1, durationSeconds);
                return true;
            }
        }
        double durationSeconds = (System.nanoTime() - startTime) / 1_000_000_000.0;
        System.out.println("--- Generation " + generationNum+ " Pre-Save Test Results ---");
        System.out.printf("Level could not be completed. Runtime: %.2f seconds%n", durationSeconds);
        return false;
    }

    private boolean testLevelForDifficulty(int generationNum, String level, int iterations, double desiredDifficulty) {
        long startTime = System.nanoTime();
        MarioGame game = new MarioGame();
        int successCount = 0;
        MarioResult result;
        for (int i = 0; i < iterations; i++) {
            result = game.runGame(new agents.robinBaumgarten.Agent(), level, 20, 0, false);
            if (result.getGameStatus() == GameStatus.WIN) {
                successCount++;
            }
        }
        double durationSeconds = (System.nanoTime() - startTime) / 1_000_000_000.0;

        double successRate = (double) successCount / iterations;
        boolean passed = successRate < desiredDifficulty;

        System.out.println("--- Generation " + generationNum+ " Pre-Save Test Results ---");
        System.out.println("Trials Passed: " + successCount + "/" + iterations);
        System.out.printf("Success Rate: %.2f%%%n", successRate * 100);
        System.out.printf("Test Duration: %.2f seconds%n", durationSeconds);

        return passed;
    }

    private void saveLevel(String level) {
        Path directory = Paths.get(saveFilepath);
        try {
            Files.createDirectories(directory);
            int levelNumber = 1;
            while (true) {
                Path filename = directory.resolve("lvl-" + levelNumber + ".txt");
                try {
                    Files.write(filename, level.getBytes(StandardCharsets.UTF_8),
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