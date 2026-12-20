package com.mervyn.marginalia.platform;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.server.level.ServerPlayer;
import team.reborn.energy.api.EnergyStorage;

class FabricEnergy {

    static int drain(ServerPlayer player, int most) {
        int left = most;
        try (Transaction transaction = Transaction.openOuter()) {
            for (ContainerItemContext item : FabricTransferHelper.items(player)) {
                long taken;
                do {
                    EnergyStorage battery = item.find(EnergyStorage.ITEM);
                    taken = battery == null ? 0 : battery.extract(left, transaction);
                    left -= (int) taken;
                } while (taken > 0 && left > 0);
            }
            transaction.commit();
        }
        return most - left;
    }
}
