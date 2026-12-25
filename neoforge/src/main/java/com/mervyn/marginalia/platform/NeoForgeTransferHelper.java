package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.platform.services.ITransferHelper;
import com.mervyn.marginalia.quest.Touch;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ItemCapability;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.PlayerInventoryWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public class NeoForgeTransferHelper implements ITransferHelper {

    @Override
    public Component fluidName(Fluid fluid) {
        return fluid.getFluidType().getDescription();
    }

    @Override
    public int drainFluid(ServerPlayer player, Predicate<Fluid> wanted, int most) {
        return drainFluid(carried(player, Capabilities.Fluid.ITEM), wanted, most);
    }

    @Override
    public int drainFluid(Touch tank, Predicate<Fluid> wanted, int most) {
        return drainFluid(placed(tank, Capabilities.Fluid.BLOCK), wanted, most);
    }

    private static int drainFluid(List<Supplier<ResourceHandler<FluidResource>>> tanks, Predicate<Fluid> wanted, int most) {
        int left = most;
        try (Transaction transaction = Transaction.openRoot()) {
            for (Supplier<ResourceHandler<FluidResource>> tank : tanks) {
                int taken;
                do {
                    taken = left == 0 ? 0 : pour(tank.get(), wanted, left, transaction);
                    left -= taken;
                } while (taken > 0);
            }
            if (left > 0 && left < FluidType.BUCKET_VOLUME && pourLastBucket(tanks, wanted, left, transaction)) {
                left = 0;
            }
            transaction.commit();
        }
        return most - left;
    }

    // Buckets give all or nothing, so the last bit takes a whole one and wastes the rest.
    private static boolean pourLastBucket(List<Supplier<ResourceHandler<FluidResource>>> tanks, Predicate<Fluid> wanted, int left, Transaction transaction) {
        try (Transaction bucket = Transaction.open(transaction)) {
            for (Supplier<ResourceHandler<FluidResource>> tank : tanks) {
                int taken;
                do {
                    taken = pour(tank.get(), wanted, FluidType.BUCKET_VOLUME, bucket);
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

    private static int pour(ResourceHandler<FluidResource> tank, Predicate<Fluid> wanted, int most, Transaction transaction) {
        int taken = 0;
        for (int index = 0; tank != null && taken == 0 && index < tank.size(); index++) {
            FluidResource fluid = tank.getResource(index);
            taken = !fluid.isEmpty() && wanted.test(fluid.getFluid()) ? tank.extract(index, fluid, most, transaction) : 0;
        }
        return taken;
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
        return drainEnergy(carried(player, Capabilities.Energy.ITEM), most);
    }

    @Override
    public int drainEnergy(Touch battery, int most) {
        return drainEnergy(placed(battery, Capabilities.Energy.BLOCK), most);
    }

    private static int drainEnergy(List<Supplier<EnergyHandler>> batteries, int most) {
        int left = most;
        try (Transaction transaction = Transaction.openRoot()) {
            for (Supplier<EnergyHandler> source : batteries) {
                int taken;
                do {
                    EnergyHandler battery = left == 0 ? null : source.get();
                    taken = battery == null ? 0 : battery.extract(left, transaction);
                    left -= taken;
                } while (taken > 0);
            }
            transaction.commit();
        }
        return most - left;
    }

    @Override
    public boolean canDrain(Touch block) {
        return Stream.concat(placed(block, Capabilities.Fluid.BLOCK).stream(), placed(block, Capabilities.Energy.BLOCK).stream()).anyMatch(source -> source.get() != null);
    }

    private static <T> List<Supplier<T>> placed(Touch block, BlockCapability<T, Direction> kind) {
        return block.sides().stream().<Supplier<T>>map(side -> () -> block.level().getCapability(kind, block.pos(), side)).toList();
    }

    private static <T> List<Supplier<T>> carried(ServerPlayer player, ItemCapability<T, ItemAccess> kind) {
        return IntStream.range(0, PlayerInventoryWrapper.of(player).size()).mapToObj(slot -> ItemAccess.forPlayerSlot(player, slot).oneByOne())
                .<Supplier<T>>map(item -> () -> item.getAmount() == 0 ? null : item.getCapability(kind)).toList();
    }
}
