package com.mervyn.marginalia;

import com.mervyn.marginalia.client.ClientConfig;
import com.mervyn.marginalia.client.Ink;
import com.mervyn.marginalia.client.JournalIcon;
import com.mervyn.marginalia.client.JournalModel;
import com.mervyn.marginalia.client.OpenKey;
import com.mervyn.marginalia.network.Payloads;
import com.mervyn.marginalia.recipe.RecipeViewer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class MarginaliaFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientConfig.load();
        RecipeViewer.find();
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Ink.FILE, Ink.loader());
        ItemModels.ID_MAPPER.put(JournalModel.ID, JournalModel.Unbaked.CODEC);
        ItemModels.ID_MAPPER.put(JournalIcon.ID, JournalIcon.Unbaked.CODEC);
        KeyMappingHelper.registerKeyMapping(OpenKey.KEY);
        ClientTickEvents.END_CLIENT_TICK.register(OpenKey::tick);
        Payloads.register(new Payloads.Registrar() {
            @Override
            public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {
                ClientPlayNetworking.registerGlobalReceiver(type, (payload, context) -> handler.accept(payload));
            }

            @Override
            public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<ServerPlayer, T> handler) {
            }
        });
    }
}
