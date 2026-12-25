package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.quest.Touch;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.server.level.ServerPlayer;
import team.reborn.energy.api.EnergyStorage;

import java.util.List;
import java.util.function.Supplier;

class FabricEnergy {

    static int drain(ServerPlayer player, int most) {
        return drain(FabricTransferHelper.items(player).stream().<Supplier<EnergyStorage>>map(item -> () -> item.find(EnergyStorage.ITEM)).toList(), most);
    }

    static int drain(Touch battery, int most) {
        return drain(batteries(battery), most);
    }

    static boolean isIn(Touch block) {
        return batteries(block).stream().anyMatch(battery -> battery.get() != null);
    }

    private static List<Supplier<EnergyStorage>> batteries(Touch block) {
        return block.sides().stream().<Supplier<EnergyStorage>>map(side -> () -> EnergyStorage.SIDED.find(block.level(), block.pos(), side)).toList();
    }

    private static int drain(List<Supplier<EnergyStorage>> batteries, int most) {
        int left = most;
        try (Transaction transaction = Transaction.openOuter()) {
            for (Supplier<EnergyStorage> source : batteries) {
                long taken;
                do {
                    EnergyStorage battery = source.get();
                    taken = battery == null ? 0 : battery.extract(left, transaction);
                    left -= (int) taken;
                } while (taken > 0 && left > 0);
            }
            transaction.commit();
        }
        return most - left;
    }
}
