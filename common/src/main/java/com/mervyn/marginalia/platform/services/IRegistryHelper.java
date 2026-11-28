package com.mervyn.marginalia.platform.services;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Item;

import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public interface IRegistryHelper {

    <T extends Item> Supplier<T> item(String name, Function<Item.Properties, T> factory);

    <T> Supplier<DataComponentType<T>> component(String name, UnaryOperator<DataComponentType.Builder<T>> builder);
}
