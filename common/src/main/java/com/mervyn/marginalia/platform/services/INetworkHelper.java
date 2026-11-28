package com.mervyn.marginalia.platform.services;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public interface INetworkHelper {

    void toPlayer(ServerPlayer player, CustomPacketPayload payload);

    void toServer(CustomPacketPayload payload);
}
