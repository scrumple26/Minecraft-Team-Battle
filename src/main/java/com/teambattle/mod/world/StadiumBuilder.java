package com.teambattle.mod.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class StadiumBuilder {

    // Field dimensions per spec: 41 long x 21 wide, 5 layers of sand ground
    public static final int FIELD_LENGTH = 41;
    public static final int FIELD_WIDTH = 21;
    public static final int GROUND_DEPTH = 5;

    // Upper level path counts per spec
    public static final int VERTICAL_PATHS = 3;
    public static final int HORIZONTAL_PATHS = 5;

    // Lobby sits directly behind the stadium (negative Z offset)
    public static final int LOBBY_WIDTH = 21;
    public static final int LOBBY_DEPTH = 15;
    public static final int LOBBY_HEIGHT = 5;

    private static BlockPos stadiumOrigin = null;
    private static BlockPos centralWallStart = null;

    public static void build(ServerLevel level, BlockPos origin) {
        stadiumOrigin = origin;
        buildGround(level, origin);
        buildWalls(level, origin);
        buildUpperLevel(level, origin);
        buildCentralWall(level, origin);
        buildLobby(level, origin);
    }

    private static void buildLobby(ServerLevel level, BlockPos origin) {
        BlockState floor = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState wall  = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState air   = Blocks.AIR.defaultBlockState();

        // Lobby is offset to the side of the stadium (positive X, negative Z)
        // Centered on the stadium's Z axis, placed to the right
        int lobbyStartX = FIELD_LENGTH + 4;
        int lobbyStartZ = 0;

        // Floor
        for (int x = lobbyStartX; x < lobbyStartX + LOBBY_DEPTH; x++) {
            for (int z = lobbyStartZ; z < lobbyStartZ + LOBBY_WIDTH; z++) {
                level.setBlockAndUpdate(origin.offset(x, 0, z), floor);
            }
        }

        // Walls and glass ceiling
        for (int x = lobbyStartX; x < lobbyStartX + LOBBY_DEPTH; x++) {
            for (int z = lobbyStartZ; z < lobbyStartZ + LOBBY_WIDTH; z++) {
                for (int y = 1; y <= LOBBY_HEIGHT; y++) {
                    boolean isEdge = (x == lobbyStartX || x == lobbyStartX + LOBBY_DEPTH - 1
                            || z == lobbyStartZ || z == lobbyStartZ + LOBBY_WIDTH - 1);
                    boolean isCeiling = (y == LOBBY_HEIGHT);
                    if (isCeiling) {
                        level.setBlockAndUpdate(origin.offset(x, y, z), glass);
                    } else if (isEdge) {
                        level.setBlockAndUpdate(origin.offset(x, y, z), wall);
                    } else {
                        level.setBlockAndUpdate(origin.offset(x, y, z), air);
                    }
                }
            }
        }

        // Entrance gap in the wall facing the stadium
        int entranceZ = lobbyStartZ + LOBBY_WIDTH / 2;
        for (int y = 1; y <= 3; y++) {
            level.setBlockAndUpdate(origin.offset(lobbyStartX, y, entranceZ), air);
            level.setBlockAndUpdate(origin.offset(lobbyStartX, y, entranceZ + 1), air);
        }
    }

    private static void buildGround(ServerLevel level, BlockPos origin) {
        BlockState sand = Blocks.SAND.defaultBlockState();
        for (int y = 0; y < GROUND_DEPTH; y++) {
            for (int x = 0; x < FIELD_LENGTH; x++) {
                for (int z = 0; z < FIELD_WIDTH; z++) {
                    level.setBlockAndUpdate(origin.offset(x, -y, z), sand);
                }
            }
        }
    }

    private static void buildWalls(ServerLevel level, BlockPos origin) {
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState();
        int wallHeight = 6;
        // Perimeter walls
        for (int x = -1; x <= FIELD_LENGTH; x++) {
            for (int y = 0; y < wallHeight; y++) {
                level.setBlockAndUpdate(origin.offset(x, y, -1), wall);
                level.setBlockAndUpdate(origin.offset(x, y, FIELD_WIDTH), wall);
            }
        }
        for (int z = -1; z <= FIELD_WIDTH; z++) {
            for (int y = 0; y < wallHeight; y++) {
                level.setBlockAndUpdate(origin.offset(-1, y, z), wall);
                level.setBlockAndUpdate(origin.offset(FIELD_LENGTH, y, z), wall);
            }
        }
    }

    private static void buildUpperLevel(ServerLevel level, BlockPos origin) {
        BlockState platform = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int upperY = 7; // Upper level height

        // Side platforms along the long walls
        for (int x = 0; x < FIELD_LENGTH; x++) {
            level.setBlockAndUpdate(origin.offset(x, upperY, -1), platform);
            level.setBlockAndUpdate(origin.offset(x, upperY, FIELD_WIDTH), platform);
        }

        // 3 single-block-wide vertical paths (running along field length)
        int[] verticalPathZ = {
            FIELD_WIDTH / 2,
            FIELD_WIDTH / 4,
            (FIELD_WIDTH * 3) / 4
        };
        for (int pathZ : verticalPathZ) {
            for (int x = 0; x < FIELD_LENGTH; x++) {
                level.setBlockAndUpdate(origin.offset(x, upperY, pathZ), platform);
                // Clear space above
                level.setBlockAndUpdate(origin.offset(x, upperY + 1, pathZ), air);
                level.setBlockAndUpdate(origin.offset(x, upperY + 2, pathZ), air);
            }
        }

        // 5 single-block-wide horizontal paths (running across field width)
        int spacing = FIELD_LENGTH / (HORIZONTAL_PATHS + 1);
        for (int i = 1; i <= HORIZONTAL_PATHS; i++) {
            int pathX = spacing * i;
            for (int z = 0; z < FIELD_WIDTH; z++) {
                level.setBlockAndUpdate(origin.offset(pathX, upperY, z), platform);
                level.setBlockAndUpdate(origin.offset(pathX, upperY + 1, z), air);
                level.setBlockAndUpdate(origin.offset(pathX, upperY + 2, z), air);
            }
        }

        // Ladders on each side to reach upper level
        BlockState ladder = Blocks.LADDER.defaultBlockState();
        for (int y = 0; y <= upperY; y++) {
            level.setBlockAndUpdate(origin.offset(0, y, FIELD_WIDTH / 2), ladder);
            level.setBlockAndUpdate(origin.offset(FIELD_LENGTH - 1, y, FIELD_WIDTH / 2), ladder);
        }
    }

    private static void buildCentralWall(ServerLevel level, BlockPos origin) {
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState();
        int centerX = FIELD_LENGTH / 2;
        int wallHeight = 8;
        centralWallStart = origin.offset(centerX, 0, 0);

        for (int y = 0; y < wallHeight; y++) {
            for (int z = 0; z < FIELD_WIDTH; z++) {
                level.setBlockAndUpdate(origin.offset(centerX, y, z), wall);
            }
        }
    }

    /** Drops (removes) the central dividing wall to start the battle. */
    public static void dropCentralWall(ServerLevel level) {
        if (centralWallStart == null) return;
        int centerX = FIELD_LENGTH / 2;
        int wallHeight = 8;
        BlockPos origin = stadiumOrigin;
        for (int y = 0; y < wallHeight; y++) {
            for (int z = 0; z < FIELD_WIDTH; z++) {
                level.setBlockAndUpdate(origin.offset(centerX, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** Restores the central wall between rounds. */
    public static void restoreCentralWall(ServerLevel level) {
        buildCentralWall(level, stadiumOrigin);
    }

    public static BlockPos getStadiumOrigin() { return stadiumOrigin; }

    /** Returns the spawn point for the red (left) team. */
    public static BlockPos getRedSpawn() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset(FIELD_LENGTH / 4, 1, FIELD_WIDTH / 2);
    }

    /** Returns the spawn point for the blue (right) team. */
    public static BlockPos getBlueSpawn() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset((FIELD_LENGTH * 3) / 4, 1, FIELD_WIDTH / 2);
    }

    /** Lobby spawn — where all players wait before the game starts. */
    public static BlockPos getLobbySpawn() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        int lobbyStartX = FIELD_LENGTH + 4;
        return stadiumOrigin.offset(lobbyStartX + LOBBY_DEPTH / 2, 1, LOBBY_WIDTH / 2);
    }

    /** Chest position for red team (behind spawn, against back wall). */
    public static BlockPos getRedChestPos() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset(2, 1, FIELD_WIDTH / 2);
    }

    /** Chest position for blue team. */
    public static BlockPos getBlueChestPos() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset(FIELD_LENGTH - 3, 1, FIELD_WIDTH / 2);
    }

    /** Red team's flag position (CTF). */
    public static BlockPos getRedFlagPos() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset(3, 1, FIELD_WIDTH / 2);
    }

    /** Blue team's flag position (CTF). */
    public static BlockPos getBlueFlagPos() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset(FIELD_LENGTH - 4, 1, FIELD_WIDTH / 2);
    }

    /** Objective spawn position (center field, DTO mode). */
    public static BlockPos getObjectivePos() {
        if (stadiumOrigin == null) return BlockPos.ZERO;
        return stadiumOrigin.offset(FIELD_LENGTH / 2, 1, FIELD_WIDTH / 2);
    }
}
