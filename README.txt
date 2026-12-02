SETUP
1.) In GenerateLevel, ensure that the MarioLevelGenerator class is generating the level
using levelGenerators.HMJ.LevelGenerator()
2.) Running the GenerateLevel class should now use our generator

All of our most recent, up-to-date levels are in levels/HMJ/lvl-[21-40].txt

THE METHOD
We settled on trying to make a rule-based system. For our generator, we split the level into a series of chunk. Starting
with the first chunk, a feature is chosen per chunk based on a series of rules, defined in chooseNextFeature in
LevelGenerator. The features are as follows:
SHALLOW HOLE - a hole with a random width of 2-5 tiles and depth of 1-4 tiles
DEEP_PIT - a hole with a random width of 2-5 tiles that goes to the bottom of the screen
RAMP_UP - a ramp with a random width of 2-5 tiles, weighted toward wider ramps
RAMP_DOWN - a ramp with a random width of 2-4 tiles, weighted toward wider ramps
PLATEAU - a raised block at the height of the preceding RAMP_UP
PIPE - a pipe with a random height between 2 and 4, placed at a randomly selected empty surface position
PLATFORM - a brick platform suspended off the ground of random width (not less than 2)
PLATFORM may also spawn a question block above it at a random x position
QUESTION_CLUSTER - similar to PLATFORM, but with some question blocks mixed in
WIDE_PIT - a deep pit of width 10 with a single platform with random width placed randomly on top of it

Feature types receive integer weights based on the previous feature and level progress. One random draw across the
total weight determines the next feature, according to these rules:

1.) No back-to-back pits: After a DEEP_PIT or SHALLOW_HOLE, the next feature is a safe landing zone (50% QUESTION_CLUSTER, 50% PLATFORM).

2.) Ramp follow-ups: After a RAMP_UP, a PLATEAU is most likely (80%); a RAMP_DOWN or DEEP_PIT each have a 10% chance.

3.) Wide pits: After a WIDE_PIT, there is a 13% chance of another WIDE_PIT if it is before 90% level progress. After a PLATFORM, a WIDE_PIT has an 18% chance during the middle 82% of level progress.

4.) Hazard scaling: Otherwise, the hazard weight (DEEP_PIT or PIPE) scales from 25% at the start to 60% at the end. DEEP_PIT receives 55% of the hazard weight; PIPE receives the rest. The remaining weight is split evenly among PLATFORM, QUESTION_CLUSTER, RAMP_UP, and SHALLOW_HOLE.

Once the feature is chosen, enemies are then given a chance to spawn in the chunk. Enemy quantity scales up depending
on how far into the level the generator is and a few rules:

Spawn chance: Scales up from ~40% to ~90% across the level.

Enemy count: Capped at 1 enemy per feature for the first 60% of the level, increasing to up to 2 enemies per feature past 60%.

Enemy types: Only walking enemies spawn in the first half (progress <= 0.5); winged enemies are added to the pool in the second half.

Once the level is generated, the A* Baumgarten agent runs through it to ensure it is beatable. Once the agent beats it,
the level is sent to a level file to be saved. If the agent cannot beat the level, the generation process starts over.

This can also be used to get a desired 