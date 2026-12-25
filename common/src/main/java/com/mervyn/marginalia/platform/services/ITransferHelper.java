package com.mervyn.marginalia.platform.services;

import com.mervyn.marginalia.quest.Touch;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;

import java.util.function.Predicate;

public interface ITransferHelper {

    Component fluidName(Fluid fluid);

    int drainFluid(ServerPlayer player, Predicate<Fluid> wanted, int most);

    int drainFluid(Touch tank, Predicate<Fluid> wanted, int most);

    boolean hasEnergy();

    Component energyUnit();

    int drainEnergy(ServerPlayer player, int most);

    int drainEnergy(Touch battery, int most);

    boolean canDrain(Touch block);
}
