package com.mervyn.marginalia;

import com.mervyn.marginalia.client.ClientConfig;
import com.mervyn.marginalia.client.Ink;
import com.mervyn.marginalia.client.JournalIcon;
import com.mervyn.marginalia.client.JournalModel;
import com.mervyn.marginalia.client.OpenKey;
import com.mervyn.marginalia.recipe.RecipeViewer;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class MarginaliaNeoForgeClient {

    public MarginaliaNeoForgeClient(IEventBus eventBus) {
        ClientConfig.load();
        RecipeViewer.find();
        eventBus.addListener((AddClientReloadListenersEvent event) -> event.addListener(Ink.FILE, Ink.loader()));
        eventBus.addListener((RegisterItemModelsEvent event) -> {
            event.register(JournalModel.ID, JournalModel.Unbaked.CODEC);
            event.register(JournalIcon.ID, JournalIcon.Unbaked.CODEC);
        });
        eventBus.addListener((RegisterKeyMappingsEvent event) -> event.register(OpenKey.KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> OpenKey.tick(Minecraft.getInstance()));
    }
}
