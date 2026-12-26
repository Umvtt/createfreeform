package dev.freeform.api;

import net.minecraft.core.BlockPos;

/** A named stop. {@code node} is the index to pass to {@link RouteHandle#call(int)}. */
public record RouteStop(int node, String name, BlockPos pos) {}
