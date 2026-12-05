package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.core.Line;
import com.mervyn.marginalia.data.BookCodecs;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

public record CommandReward(String command, Line label, Optional<Item> icon) implements GivenReward {

    public static final MapCodec<CommandReward> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("command").forGetter(CommandReward::command),
            BookCodecs.LINE.fieldOf("label").forGetter(CommandReward::label),
            BookCodecs.ICON.forGetter(CommandReward::icon)
    ).apply(instance, CommandReward::new));

    @Override
    public void give(ServerPlayer player) {
        player.level().getServer().getCommands().performPrefixedCommand(
                player.createCommandSourceStack().withSuppressedOutput().withPermission(LevelBasedPermissionSet.GAMEMASTER), command);
    }

    @Override
    public ItemStack picture() {
        return new ItemStack(icon.orElse(Items.PAPER));
    }

    @Override
    public Optional<Component> describe() {
        return Optional.of(GivenReward.text(label));
    }
}
