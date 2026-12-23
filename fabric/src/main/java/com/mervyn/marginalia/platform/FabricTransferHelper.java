package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.platform.services.ITransferHelper;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;

import java.util.List;
import java.util.function.Predicate;

public class FabricTransferHelper implements ITransferHelper {

    private static final long DROPLETS_PER_MB = FluidConstants.BUCKET / 1000;

    @Override
    public Component fluidName(Fluid fluid) {
        return FluidVariantAttributes.getName(FluidVariant.of(fluid));
    }

    // A bottle holds a third of a bucket, which isn't a whole number of mB, so bottles only count once enough of them together make one.
    @Override
    public int drainFluid(ServerPlayer player, Predicate<Fluid> wanted, int most) {
        List<ContainerItemContext> items = items(player);
        long left = most * DROPLETS_PER_MB;
        try (Transaction transaction = Transaction.openOuter()) {
            for (ContainerItemContext item : items) {
                left -= pourWhole(List.of(item), wanted, left, transaction);
            }
            left -= pourWhole(items, wanted, left, transaction);
            transaction.commit();
        }
        return most - (int) (left / DROPLETS_PER_MB);
    }

    static List<ContainerItemContext> items(ServerPlayer player) {
        return PlayerInventoryStorage.of(player).getSlots().stream().map(slot -> ContainerItemContext.ofPlayerSlot(player, slot)).toList();
    }

    private static long pourWhole(List<ContainerItemContext> items, Predicate<Fluid> wanted, long most, TransactionContext transaction) {
        long ask = most;
        while (ask > 0) {
            try (Transaction attempt = Transaction.openNested(transaction)) {
                long poured = 0;
                for (ContainerItemContext item : items) {
                    poured += pour(item, wanted, ask - poured, attempt);
                }
                long odd = poured % DROPLETS_PER_MB;
                if (odd == 0) {
                    attempt.commit();
                    return poured;
                }
                ask = poured - odd;
            }
        }
        return 0;
    }

    private static long pour(ContainerItemContext item, Predicate<Fluid> wanted, long most, TransactionContext transaction) {
        long poured = 0;
        long taken;
        do {
            Storage<FluidVariant> tank = item.find(FluidStorage.ITEM);
            FluidVariant fluid = StorageUtil.findExtractableResource(tank, variant -> wanted.test(variant.getFluid()), transaction);
            taken = fluid == null ? 0 : tank.extract(fluid, most - poured, transaction);
            poured += taken;
        } while (taken > 0 && poured < most);
        return poured;
    }

    @Override
    public boolean hasEnergy() {
        return Services.PLATFORM.isModLoaded("team_reborn_energy");
    }

    @Override
    public Component energyUnit() {
        return Component.translatable("marginalia.unit.e");
    }

    @Override
    public int drainEnergy(ServerPlayer player, int most) {
        return hasEnergy() ? FabricEnergy.drain(player, most) : 0;
    }
}
