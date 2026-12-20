package com.mervyn.marginalia.quest;

import com.mervyn.marginalia.data.BookFiles;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

record Sight(int tick, Optional<BlockState> block, Optional<EntityType<?>> entity, double distance) {

    private static final Map<ServerPlayer, Sight> LAST = new WeakHashMap<>();

    static Sight of(ServerPlayer player) {
        int tick = player.level().getServer().getTickCount();
        Sight last = LAST.get(player);
        if (last == null || last.tick != tick) {
            last = look(player, tick);
            LAST.put(player, last);
        }
        return last;
    }

    private static double farthest(ServerPlayer player) {
        double wanted = BookFiles.loaded().library().chapters().values().stream()
                .flatMap(chapter -> chapter.quests().values().stream())
                .flatMap(quest -> quest.objectives().values().stream())
                .filter(LookObjective.class::isInstance)
                .mapToDouble(objective -> ((LookObjective) objective).reach(player))
                .max().orElse(0);
        return Math.min(wanted, player.level().getServer().getPlayerList().getViewDistance() * SectionPos.SECTION_SIZE);
    }

    private static Sight look(ServerPlayer player, int tick) {
        double farthest = farthest(player);
        Vec3 eyes = player.getEyePosition();
        HitResult block = player.pick(farthest, 1, false);
        Vec3 end = block.getLocation();
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(player, eyes, end, player.getBoundingBox().expandTowards(end.subtract(eyes)).inflate(1),
                EntitySelector.CAN_BE_PICKED, end.distanceToSqr(eyes));
        if (entity != null) {
            return new Sight(tick, Optional.empty(), Optional.of(entity.getEntity().getType()), entity.getLocation().distanceTo(eyes));
        }
        return new Sight(tick, block instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK ? Optional.of(player.level().getBlockState(hit.getBlockPos())) : Optional.empty(),
                Optional.empty(), end.distanceTo(eyes));
    }
}
