package com.mervyn.marginalia.platform;

import com.mervyn.marginalia.Constants;
import com.mervyn.marginalia.platform.services.IRegistryHelper;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class FabricRegistryHelper implements IRegistryHelper {

    @Override
    public <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Constants.id(name));
        T registered = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        return () -> registered;
    }

    @Override
    public <T> Supplier<DataComponentType<T>> component(String name, UnaryOperator<DataComponentType.Builder<T>> builder) {
        DataComponentType<T> registered = Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE,
                Constants.id(name),
                builder.apply(DataComponentType.builder()).build()
        );
        return () -> registered;
    }
}
