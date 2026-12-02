package levelGenerators.HMJ;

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
    private final int CHUNK_WIDTH = 6;
    private final int MAX_FEATURE_WIDTH = 2;
    private final int STARTING_AREA_CHUNK_WIDTH = 2;
    private final double DESIRED_DIFFICULTY = 0.5;

    private final String saveFilepath = "levels/HMJ/";
    private Random rand;

    private enum FeatureType {
        SHALLOW_HOLE, DEEP_PIT, RAMP_UP, RAMP_DOWN, PLATEAU, PIPE, PLATFORM, QUESTION_CLUSTER, WIDE_PIT
    }

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        this.rand = new Random();
        int generationNumber = 0;
        int GROUND_HEIGHT_FROM_BOTTOM = rand.nextInt(1, 6);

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
            
            FeatureType prevFeature = FeatureType.QUESTION_CLUSTER;
            int previousRampUpHeight = 0;
            int chunkNum = STARTING_AREA_CHUNK_WIDTH;
            while (chunkNum < TOTAL_CHUNKS) {
                int chunksRemaining = TOTAL_CHUNKS - chunkNum;
                int featureChunkWidth = rand.nextInt(Math.min(chunksRemaining, MAX_FEATURE_WIDTH)) + 1; // Random width between 1-3 chunks, accounting for available space
                int featureTileWidth = featureChunkWidth * CHUNK_WIDTH;
                int chunkStartX = EXCESS_TILES + chunkNum * CHUNK_WIDTH;
                double progress = (double) chunkNum / TOTAL_CHUNKS;

                FeatureType current = chooseNextFeature(prevFeature, progress);

                switch (current) {
                    case SHALLOW_HOLE:
                        int shallowHoleWidth = rand.nextInt(2, 6);
                        int shallowHoleDepth = rand.nextInt(1, 5);
                        clearHole(model, chunkStartX, GROUND_Y, shallowHoleWidth, shallowHoleDepth);
                        break;
                    case DEEP_PIT:
                        int deepPitWidth = rand.nextInt(2, 6);
                        int deepPitX = chunkStartX + (featureTileWidth - deepPitWidth) / 2;
                        clearHoleToBottom(model, deepPitX, GROUND_Y, deepPitWidth);
                        break;
                    case RAMP_UP:
                        int rampUpWidth = Math.max(rand.nextInt(2, 6), rand.nextInt(2, 6));
                        buildRampUp(model, chunkStartX, SURFACE_Y, rampUpWidth);
                        previousRampUpHeight = rampUpWidth;
                        break;
                    case RAMP_DOWN:
                        int rampDownWidth = Math.max(rand.nextInt(2, 5), rand.nextInt(2, 5));
                        buildRampDown(model, chunkStartX, SURFACE_Y, rampDownWidth);
                        break;
                    case PLATEAU:
                        buildBlock(model, chunkStartX, SURFACE_Y, previousRampUpHeight, featureTileWidth);
                        break;
                    case PIPE:
                        int pipeHeight = rand.nextInt(3) + 2;
                        ArrayList<int[]> pipeSpawnTiles = findEmptySurfaceTiles(
                                model, chunkStartX, 0,
                                Math.min(chunkStartX + featureTileWidth - 2, LEVEL_WIDTH - 2),
                                LEVEL_HEIGHT);
                        if (!pipeSpawnTiles.isEmpty()) {
                            int[] spawn = pipeSpawnTiles.get(rand.nextInt(pipeSpawnTiles.size()));
                            placePipe(model, spawn[0], spawn[1], pipeHeight);
                        }
                        break;
                    case PLATFORM:
                        buildFloatingPlatform(model, chunkStartX + 2, SURFACE_Y - 3, Math.min(featureTileWidth - 4, 6));
                        break;
                    case QUESTION_CLUSTER:
                        buildQuestionCluster(model, chunkStartX + 2, SURFACE_Y - 3, 5);
                        break;
                    case WIDE_PIT:
                        buildWidePit(model, chunkStartX, SURFACE_Y, 10);
                        break;
                }

                // Scale enemy spawn chance and count as the player progresses
                double enemyChance = 0.4 + (0.05 * progress);
                int maxEnemies = progress > 0.6 ? 2 : 1;
                if (rand.nextDouble() < enemyChance) {
                    ArrayList<int[]> freeTiles = findEmptySurfaceTiles(model, chunkStartX, 0, chunkStartX + featureTileWidth - 1, LEVEL_HEIGHT);
                    for (int e = 0; e < maxEnemies && !freeTiles.isEmpty(); e++) {
                        int[] coord = freeTiles.remove(rand.nextInt(freeTiles.size()));
                        // Introduce winged enemies only in the second half of the level
                        char enemyType = progress > 0.5 ? generateRandomEnemy() : generateRandomEnemy(false);
                        placeEnemy(model, coord[0], coord[1], enemyType);
                    }
                }

                if (current != FeatureType.RAMP_UP) {
                    previousRampUpHeight = 0;
                }
                prevFeature = current;
                chunkNum += featureChunkWidth;
            }

            generationNumber++;
        } while (!testLevelForCompletion(generationNumber, model.getMap(), 3)
                || !testLevelForDifficulty(generationNumber, model.getMap(), 10, DESIRED_DIFFICULTY));

        saveLevel(model.getMap());
        return model.getMap();
    }

    // Picks the next terrain feature using transition rules and level progression
    private FeatureType chooseNextFeature(FeatureType prev, double progress) {
        FeatureType[] features = FeatureType.values();
        int[] weights = new int[features.length];
        final int totalWeight = 10_000;

        // Avoid back-to-back pits so the player has a landing zone
        if (prev == FeatureType.DEEP_PIT || prev == FeatureType.SHALLOW_HOLE) {
            weights[FeatureType.QUESTION_CLUSTER.ordinal()] = totalWeight / 2;
            weights[FeatureType.PLATFORM.ordinal()] = totalWeight / 2;
        } else if (prev == FeatureType.RAMP_UP) {
            weights[FeatureType.PLATEAU.ordinal()] = totalWeight * 8 / 10;
            weights[FeatureType.RAMP_DOWN.ordinal()] = totalWeight / 10;
            weights[FeatureType.DEEP_PIT.ordinal()] = totalWeight / 10;
        } else {
            int defaultFeatureWeight = totalWeight;

            // Allow back-to-back wide pits (rarely)
            if (prev == FeatureType.WIDE_PIT && progress < 0.9) {
                weights[FeatureType.WIDE_PIT.ordinal()] = totalWeight * 13 / 100;
                defaultFeatureWeight -= weights[FeatureType.WIDE_PIT.ordinal()];
            }

            // Chain aerial sections together for cohesive pacing
            if (prev == FeatureType.PLATFORM) {
                if (progress > 0.08 && progress < 0.9) {
                    weights[FeatureType.WIDE_PIT.ordinal()] = totalWeight * 18 / 100;
                    weights[FeatureType.PLATFORM.ordinal()] = totalWeight * 2 / 100;
                } else {
                    weights[FeatureType.PLATFORM.ordinal()] = totalWeight / 5;
                }
                defaultFeatureWeight -= totalWeight / 5;
            }

            // Increase hazard frequency later in the level
            double hazardThreshold = 0.25 + (0.35 * progress);
            int hazardWeight = (int) Math.round(defaultFeatureWeight * hazardThreshold);
            weights[FeatureType.DEEP_PIT.ordinal()] += hazardWeight * 55 / 100;
            weights[FeatureType.PIPE.ordinal()] += hazardWeight - hazardWeight * 55 / 100;

            FeatureType[] safeOptions = {
                FeatureType.PLATFORM, FeatureType.QUESTION_CLUSTER, FeatureType.RAMP_UP, FeatureType.SHALLOW_HOLE
            };
            int safeWeight = defaultFeatureWeight - hazardWeight;
            int safeBaseWeight = safeWeight / safeOptions.length;
            int safeRemainder = safeWeight % safeOptions.length;
            for (int i = 0; i < safeOptions.length; i++) {
                weights[safeOptions[i].ordinal()] += safeBaseWeight + (i < safeRemainder ? 1 : 0);
            }
        }

        int sumOfWeights = 0;
        for (int weight : weights) {
            sumOfWeights += weight;
        }

        int selection = rand.nextInt(1, sumOfWeights + 1);
        for (FeatureType feature : features) {
            int weight = weights[feature.ordinal()];
            if (selection <= weight) {
                return feature;
            }
            selection -= weight;
        }

        throw new IllegalStateException("Feature weights did not select a feature");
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

    private void buildWidePit(MarioLevelModel model, int x, int y, int width){
        clearHoleToBottom(model, x, y, width);
        int startX = x + rand.nextInt(3, 7);
        int platformWidth = width/4 + rand.nextInt(0, 3);
        buildBlock(model, startX, y + 1, 1, platformWidth);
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
        } else {
            if (rand.nextDouble() < 0.5) {
                int questionX = x + rand.nextInt(width);
                char questionBlock = rand.nextDouble() < 0.3
                        ? MarioLevelModel.SPECIAL_QUESTION_BLOCK
                        : MarioLevelModel.COIN_QUESTION_BLOCK;
                model.setBlock(questionX, y - 3, questionBlock);
            }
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
        boolean passed = successRate > desiredDifficulty;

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