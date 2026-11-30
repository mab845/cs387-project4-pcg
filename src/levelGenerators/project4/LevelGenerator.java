package levelGenerators.project4;

import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioTimer;

public class LevelGenerator implements MarioLevelGenerator {

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        model.clearMap();

        // Generate here

        return model.getMap();
    }

    @Override
    public String getGeneratorName() {
        return "CellularAutomataLevelGenerator";
    }
}
