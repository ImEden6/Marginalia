package com.mervyn.marginalia.client;

import com.mervyn.marginalia.Constants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Util;

public class BookSounds {

    private static final SoundEvent PAGE = sound("page_turn");
    private static final SoundEvent RIFFLE = sound("riffle");
    private static final SoundEvent PENCIL = sound("pencil");
    private static final SoundEvent COLOURING = sound("colouring");
    private static final SoundEvent SEAL = sound("seal_crack");
    private static final SoundEvent REWARD = sound("reward_land");
    private static final SoundEvent STICK = sound("note_stick");
    private static final SoundEvent PEEL = sound("note_peel");
    private static final SoundEvent RIBBON = sound("ribbon");
    private static final SoundEvent OPEN = sound("book_open");
    private static final SoundEvent CLOSE = sound("book_close");
    private static final int PAGE_GAP = 70;
    private static final int QUIET = 400;
    private static final float SOFTER = 0.8F;
    private static final float QUIETEST = 0.5F;
    private static final float PITCH_DRIFT = 0.05F;
    private static final float PITCH_STEP = 1 / 12F;
    private static final float HIGHEST_PITCH = 4 / 3F;

    private static SoundInstance lastPage;
    private static long lastPageAt;
    private static float burst = 1;

    private static SoundEvent sound(String name) {
        return SoundEvent.createVariableRangeEvent(Constants.id(name));
    }

    private static SoundInstance play(SoundEvent sound, float volume) {
        return play(sound, 1 + PITCH_DRIFT * (2 * (float) Math.random() - 1), volume);
    }

    private static SoundInstance play(SoundEvent sound, float pitch, float volume) {
        SoundInstance instance = SimpleSoundInstance.forUI(sound, pitch, volume);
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
        burst = now - lastPageAt > QUIET ? 1 : Math.max(QUIETEST, burst * SOFTER);
        page(PAGE, burst, now);
    }

    public static void riffle() {
        page(RIFFLE, 1, Util.getMillis());
    }

    private static void page(SoundEvent sound, float volume, long now) {
        if (lastPage != null) {
            manager().stop(lastPage);
        }
        lastPage = play(sound, volume);
        lastPageAt = now;
    }

    public static void pencil() {
        play(PENCIL, 1);
    }

    public static void colouring() {
        play(COLOURING, 1);
    }

    public static void sealCracks() {
        play(SEAL, 1);
    }

    public static void rewardLands(int index) {
        play(REWARD, Math.min(HIGHEST_PITCH, 1 + PITCH_STEP * index), 1);
    }

    public static void noteSticks() {
        play(STICK, 1);
    }

    public static void notePeels() {
        play(PEEL, 1);
    }

    public static void ribbon() {
        play(RIBBON, 1);
    }

    public static void open() {
        play(OPEN, 1);
    }

    public static void close() {
        play(CLOSE, 1);
    }
}
