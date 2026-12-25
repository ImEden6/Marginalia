package com.mervyn.marginalia.quest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public record Touch(Level level, BlockPos pos, Direction side) {

    public List<Direction> sides() {
        return Stream.concat(Stream.of(side), Arrays.stream(Direction.values())).distinct().toList();
    }
}
