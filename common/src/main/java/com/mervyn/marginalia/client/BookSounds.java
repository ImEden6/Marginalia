package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;

public class BookSounds {

    private static final SoundEvent PAGE = sound("page_turn");
    private static final SoundEvent RIFFLE = sound("riffle");
    private static final SoundEvent PENCIL = sound("pencil");
    private static final SoundEvent COLOURING = sound("colouring");
    private static final SoundEvent SEAL = sound("seal_crack");
    private static final SoundEvent STICK = sound("note_stick");
    private static final SoundEvent PEEL = sound("note_peel");
    private static final SoundEvent RIBBON = sound("ribbon");
    private static final SoundEvent OPEN = sound("book_open");
    private static final SoundEvent CLOSE = sound("book_close");
    private static final int PAGE_GAP = 70;
    private static final int QUIET = 400;

    private static SoundInstance lastPage;
    private static long lastPageAt;
    private static float burst = 1;

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(Constants.id(name));
    }

    private static SoundInstance play(SoundEvent sound, float low, float high, float volume) {
        SoundInstance instance = SimpleSoundInstance.forUI(sound, low + (float) Math.random() * (high - low), volume);
        manager().play(instance);
        return instance;
    }

    private static SoundManager manager() {
        return Minecraft.getInstance().getSoundManager();
    }

    public static void pageTurn() {
        long now = Util.getMillis();
        if (now - lastPageAt < PAGE_GAP) {
            return;
        }
        burst = now - lastPageAt > QUIET ? 1 : Math.max(0.5F, burst * 0.8F);
        page(PAGE, 0.6F * burst, now);
    }

    public static void riffle() {
        page(RIFFLE, 0.6F, Util.getMillis());
    }

    private static void page(SoundEvent sound, float volume, long now) {
        if (lastPage != null) {
            manager().stop(lastPage);
        }
        lastPage = play(sound, 0.95F, 1.05F, volume);
        lastPageAt = now;
    }

    public static void pencil() {
        play(PENCIL, 0.95F, 1.08F, 0.5F);
    }

    public static void colouring() {
        play(COLOURING, 0.97F, 1.03F, 0.45F);
    }

    public static void sealCracks() {
        play(SEAL, 0.95F, 1.05F, 0.6F);
    }

    public static void rewardLands(int index) {
        float pitch = Math.min(1.6F, 1.2F + 0.1F * index);
        play(SoundEvents.ITEM_PICKUP, pitch, pitch, 0.08F);
    }

    public static void noteSticks() {
        play(STICK, 0.95F, 1.08F, 0.5F);
    }

    public static void notePeels() {
        play(PEEL, 0.95F, 1.08F, 0.5F);
    }

    public static void ribbon() {
        play(RIBBON, 0.95F, 1.05F, 0.5F);
    }

    public static void open() {
        play(OPEN, 0.97F, 1.03F, 0.6F);
    }

    public static void close() {
        play(CLOSE, 0.97F, 1.03F, 0.6F);
    }
}
