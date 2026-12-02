SETUP
1.) In GenerateLevel, ensure that the MarioLevelGenerator class is generating the level
using levelGenerators.HMJ.LevelGenerator()
2.) Running the GenerateLevel class should now use our generator

All of our most recent, up-to-date levels are in levels/HMJ/lvl-[21-40].txt

THE METHOD
We settled on trying to make a rule-based system. For our generator, we split the level into a series of chunk. Starting
with the first chunk, a feature is chosen per chunk based on a series of rules, defined in chooseNextFeature in
LevelGenerator. The features are as follows:
SHALLOW HOLE - a shallow hole of depth 3 and width 5, can be the same as a DEEP_PIT depending on map height
DEEP_PIT - a hole in the map of width 3, goes all the way to the bottom of the screen
RAMP_UP - a ramp up of width 4
RAMP_DOWN - a ramp down of width 4
PIPE - a pipe with a random height between 2 and 4
PLATFORM - a brick platform suspended off the ground of random width (not less than 2)
QUESTION_CLUSTER - similar to PLATFORM, but with some question blocks mixed in
WIDE_PIT - a deep pit of width 10 with a single platform with random width placed randomly on top of it

From these features, a random double is taken as a roll and used to determine which features get placed, according to
the rules below:

1.) No back-to-back pits: After a DEEP_PIT or SHALLOW_HOLE, the next feature is always a safe landing zone (50% QUESTION_CLUSTER, 50% PLATFORM).

2.) Exception to back-to-back pits: there is a 10% chance that a WIDE_PIT may generate immediately after another WIDE_PIT if it is not the last chunk

3.) Platform chaining: After a PLATFORM, there is a 45% chance to spawn another PLATFORM to keep aerial sections cohesive.
There is also a small chance (33%) that a WIDE_PIT may spawn

4.) Ramp follow-ups: After a RAMP_UP, the next feature is always either a RAMP_DOWN (60%) or a DEEP_PIT (40%).

5.) Hazard scaling: If none of the above trigger, the chance of spawning a hazard (DEEP_PIT or PIPE, 50/50 split) scales up
from 25% at the start to 60% at the end (0.25 + 0.35 * progress).

6.) Safe fallback: Otherwise, it picks evenly from PLATFORM, QUESTION_CLUSTER, RAMP_UP, or SHALLOW_HOLE.

Once the feature is chosen, enemies are then given a chance to spawn in the chunk. Enemy quantity scales up depending
on how far into the level the generator is and a few rules:

Spawn chance: Scales up from ~40% to ~90% across the level.

Enemy count: Capped at 1 enemy per feature for the first 60% of the level, increasing to up to 2 enemies per feature past 60%.

Enemy types: Only walking enemies spawn in the first half (progress <= 0.5); winged enemies are added to the pool in the second half.

Once the level is generated, the A* Baumgarten agent runs through it to ensure it is beatable. Once the agent beats it,
the level is sent to a level file to be saved. If the agent cannot beat the level, the generation process starts over.