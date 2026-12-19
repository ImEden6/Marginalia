package com.mervyn.marginalia;

import com.mervyn.marginalia.command.JournalCommand;
import com.mervyn.marginalia.data.BookFiles;
import com.mervyn.marginalia.data.FileWatcher;
import com.mervyn.marginalia.item.JournalNotes;
import com.mervyn.marginalia.item.ModItems;
import com.mervyn.marginalia.network.Payloads;
import com.mervyn.marginalia.platform.NeoForgeRegistryHelper;
import com.mervyn.marginalia.quest.QuestEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

@Mod(Constants.MOD_ID)
public class MarginaliaNeoForge {

    private static final String PROTOCOL = "1";

    public MarginaliaNeoForge(IEventBus eventBus) {
        Marginalia.init();
        NeoForgeRegistryHelper.register(eventBus);
        eventBus.addListener(MarginaliaNeoForge::registerPayloads);
        eventBus.addListener(MarginaliaNeoForge::fillCreativeTabs);
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) -> event.addListener(BookFiles.ID, new BookFiles()));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.getRelevantPlayers().forEach(QuestEvents::sync));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> JournalCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((LivingDeathEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                JournalNotes.died(player);
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> QuestEvents.measure((ServerPlayer) event.getEntity()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            QuestEvents.tick(event.getServer());
            FileWatcher.tick(event.getServer());
        });
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.JOURNAL.get());
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        Payloads.register(new Payloads.Registrar() {
            @Override
            public <T extends CustomPacketPayload> void toClient(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, Consumer<T> handler) {
                registrar.playToClient(type, codec, (payload, context) -> handler.accept(payload));
            }

            @Override
            public <T extends CustomPacketPayload> void toServer(CustomPacketPayload.Type<T> type, StreamCodec<? super RegistryFriendlyByteBuf, T> codec, BiConsumer<ServerPlayer, T> handler) {
                registrar.playToServer(type, codec, (payload, context) -> handler.accept((ServerPlayer) context.player(), payload));
            }
        });
    }
}
