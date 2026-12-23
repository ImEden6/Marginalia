package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.platform.services.ITransferHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.function.Predicate;

public class NeoForgeTransferHelper implements ITransferHelper {

    private interface Drain {

        int from(ItemAccess item, int most, Transaction transaction);
    }

    @Override
    public Component fluidName(Fluid fluid) {
        return fluid.getFluidType().getDescription();
    }

    @Override
    public int drainFluid(ServerPlayer player, Predicate<Fluid> wanted, int most) {
        return drain(player, most, (item, left, transaction) -> {
            ResourceHandler<FluidResource> tank = item.getCapability(Capabilities.Fluid.ITEM);
            int taken = 0;
            for (int index = 0; tank != null && taken == 0 && index < tank.size(); index++) {
                FluidResource fluid = tank.getResource(index);
                taken = !fluid.isEmpty() && wanted.test(fluid.getFluid()) ? tank.extract(index, fluid, left, transaction) : 0;
            }
            return taken;
        });
    }

    @Override
    public boolean hasEnergy() {
        return true;
    }

    @Override
    public Component energyUnit() {
        return Component.translatable("marginalia.unit.fe");
    }

    @Override
    public int drainEnergy(ServerPlayer player, int most) {
        return drain(player, most, (item, left, transaction) -> {
            EnergyHandler battery = item.getCapability(Capabilities.Energy.ITEM);
            return battery == null ? 0 : battery.extract(left, transaction);
        });
    }

    private static int drain(ServerPlayer player, int most, Drain drain) {
        int left = most;
        try (Transaction transaction = Transaction.openRoot()) {
            for (int slot = 0; slot < PlayerInventoryWrapper.of(player).size(); slot++) {
                ItemAccess item = ItemAccess.forPlayerSlot(player, slot).oneByOne();
                int taken;
                do {
                    taken = left == 0 || item.getAmount() == 0 ? 0 : drain.from(item, left, transaction);
                    left -= taken;
                } while (taken > 0);
            }
            transaction.commit();
        }
        return most - left;
    }
}
