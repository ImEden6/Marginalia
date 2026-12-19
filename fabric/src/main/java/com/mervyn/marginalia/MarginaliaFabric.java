package com.mervyn.marginalia;

import com.mervyn.marginalia.command.JournalCommand;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.FileWatcher;
import com.mervyn.marginalia.item.JournalNotes;
import com.mervyn.marginalia.item.ModItems;
import com.mervyn.marginalia.network.Payloads;
import com.mervyn.marginalia.quest.QuestEvents;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.CreativeModeTabs;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class MarginaliaFabric implements ModInitializer {

    @Override
    public void onInitialize() {
        Marginalia.init();
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(BookFiles.ID, new BookFiles());
        ServerLifecycleEvents.SYNC_DATA_PACK_CONTENTS.register((player, joined) -> QuestEvents.sync(player));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> JournalCommand.register(dispatcher));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, damage) -> {
            if (entity instanceof ServerPlayer player) {
                JournalNotes.died(player);
            }
            return true;
        });
        ServerPlayerEvents.LEAVE.register(QuestEvents::measure);
        ServerTickEvents.END_SERVER_TICK.register(QuestEvents::tick);
        ServerTickEvents.END_SERVER_TICK.register(FileWatcher::tick);
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> output.accept(ModItems.JOURNAL.get()));
        Payloads.register(new Payloads.Registrar() {
            @Override
            public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {
                PayloadTypeRegistry.clientboundPlay().register(type, codec);
            }

            @Override
            public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<ServerPlayer, T> handler) {
                PayloadTypeRegistry.serverboundPlay().register(type, codec);
                ServerPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(context.player(), payload));
            }
        });
    }
}
