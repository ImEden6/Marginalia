package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.platform.services.ITransferHelper;
import com.mervyn.marginalia.quest.Touch;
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
import java.util.function.Supplier;

public class FabricTransferHelper implements ITransferHelper {

    private static final long DROPLETS_PER_MB = FluidConstants.BUCKET / 1000;

    @Override
    public Component fluidName(Fluid fluid) {
        return FluidVariantAttributes.getName(FluidVariant.of(fluid));
    }

    @Override
    public int drainFluid(ServerPlayer player, Predicate<Fluid> wanted, int most) {
        return drainFluid(items(player).stream().<Supplier<Storage<FluidVariant>>>map(item -> () -> item.find(FluidStorage.ITEM)).toList(), wanted, most);
    }

    @Override
    public int drainFluid(Touch tank, Predicate<Fluid> wanted, int most) {
        return drainFluid(tanks(tank), wanted, most);
    }

    private static List<Supplier<Storage<FluidVariant>>> tanks(Touch block) {
        return block.sides().stream().<Supplier<Storage<FluidVariant>>>map(side -> () -> FluidStorage.SIDED.find(block.level(), block.pos(), side)).toList();
    }

    // A bottle holds a third of a bucket, which isn't a whole number of mB, so bottles only count once enough of them together make one.
    private static int drainFluid(List<Supplier<Storage<FluidVariant>>> tanks, Predicate<Fluid> wanted, int most) {
        long left = most * DROPLETS_PER_MB;
        try (Transaction transaction = Transaction.openOuter()) {
            for (Supplier<Storage<FluidVariant>> tank : tanks) {
                left -= pourWhole(List.of(tank), wanted, left, transaction);
            }
            left -= pourWhole(tanks, wanted, left, transaction);
            if (left > 0 && left < FluidConstants.BUCKET && pourLastBucket(tanks, wanted, left, transaction)) {
                left = 0;
            }
            transaction.commit();
        }
        return most - (int) (left / DROPLETS_PER_MB);
    }

    static List<ContainerItemContext> items(ServerPlayer player) {
        return PlayerInventoryStorage.of(player).getSlots().stream().map(slot -> ContainerItemContext.ofPlayerSlot(player, slot)).toList();
    }

    // Buckets give all or nothing, so the last bit takes a whole one and wastes the rest.
    private static boolean pourLastBucket(List<Supplier<Storage<FluidVariant>>> tanks, Predicate<Fluid> wanted, long left, TransactionContext transaction) {
        try (Transaction bucket = Transaction.openNested(transaction)) {
            for (Supplier<Storage<FluidVariant>> tank : tanks) {
                long taken;
                do {
                    taken = pourOnce(tank, wanted, FluidConstants.BUCKET, bucket);
                    left -= taken;
                    if (left <= 0) {
                        bucket.commit();
                        return true;
                    }
                } while (taken > 0);
            }
        }
        return false;
    }

    private static long pourWhole(List<Supplier<Storage<FluidVariant>>> tanks, Predicate<Fluid> wanted, long most, TransactionContext transaction) {
        long ask = most;
        while (ask > 0) {
            try (Transaction attempt = Transaction.openNested(transaction)) {
                long poured = 0;
                for (Supplier<Storage<FluidVariant>> tank : tanks) {
                    poured += pour(tank, wanted, ask - poured, attempt);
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

    private static long pour(Supplier<Storage<FluidVariant>> tank, Predicate<Fluid> wanted, long most, TransactionContext transaction) {
        long poured = 0;
        long taken;
        do {
            taken = pourOnce(tank, wanted, most - poured, transaction);
            poured += taken;
        } while (taken > 0 && poured < most);
        return poured;
    }

    private static long pourOnce(Supplier<Storage<FluidVariant>> source, Predicate<Fluid> wanted, long most, TransactionContext transaction) {
        Storage<FluidVariant> tank = source.get();
        FluidVariant fluid = StorageUtil.findExtractableResource(tank, variant -> wanted.test(variant.getFluid()), transaction);
        return fluid == null ? 0 : tank.extract(fluid, most, transaction);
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

    @Override
    public int drainEnergy(Touch battery, int most) {
        return hasEnergy() ? FabricEnergy.drain(battery, most) : 0;
    }

    @Override
    public boolean canDrain(Touch block) {
        return tanks(block).stream().anyMatch(tank -> tank.get() != null) || hasEnergy() && FabricEnergy.isIn(block);
    }
}
