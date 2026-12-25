package com.mervyn.marginalia.client;

import com.mervyn.marginalia.core.Library;
import com.mervyn.marginalia.core.Quest;
import com.mervyn.marginalia.core.QuestProgress;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class Moments {

    private static final long AFTER_LANDING = 150;
    private static final long BETWEEN_TICKS = 220;
    private static final int STAGGERED_TICKS = 4;
    private static final long TICK = 180;
    private static final long BEFORE_COLOURING = 200;
    private static final float COLOURING = 500;
    private static final long SPLIT = 80;
    private static final long PATIENCE = 1000;

    private static final Set<String> UNSEEN = new HashSet<>();
    private static final Map<String, Float> COLOURED = new HashMap<>();

    private static String empty = "";

    private record Seal(long pressed, long broken) {
    }

    private final Map<String, Long> ticks = new HashMap<>();
    private final Map<String, Seal> seals = new HashMap<>();
    private final Map<String, Map<String, String>> picks = new HashMap<>();
    private final Set<String> colouring = new HashSet<>();
    private final Set<String> passedNow = new HashSet<>();
    private long now;
    private long before;
    private boolean reading;
    private long nextTick;
    private int ticksOnSpread;
    private long lastTickEnds;

    static void forget() {
        UNSEEN.clear();
        COLOURED.clear();
    }

    static void changed(String id, Quest quest, QuestProgress old, QuestProgress fresh) {
        quest.objectives().forEach((name, objective) -> {
            if (!old.isDone(quest, name) && fresh.isDone(quest, name)) {
                UNSEEN.add(Library.questId(id, name));
            }
        });
        if (!old.complete() && fresh.complete()) {
            UNSEEN.add(id);
        }
        COLOURED.merge(id, Math.min(old.fraction(quest), fresh.fraction(quest)), Math::min);
    }

    static void cameUpEmpty(String key) {
        empty = key;
    }

    static boolean isEmpty(String key) {
        return key.equals(empty);
    }

    public void frame(long now, boolean reading) {
        passedNow.clear();
        before = this.now;
        this.now = now;
        if (reading && !this.reading) {
            nextTick = now + AFTER_LANDING;
            lastTickEnds = now;
            ticksOnSpread = 0;
        }
        this.reading = reading;
    }

    private boolean passed(String moment, long time) {
        return before < time && now >= time && passedNow.add(moment);
    }

    public float objectiveTick(String quest, String objective, boolean done) {
        return tick(Library.questId(quest, objective), done);
    }

    public float tick(String key, boolean done) {
        if (!done) {
            return 0;
        }
        if (UNSEEN.contains(key)) {
            if (!reading) {
                return 0;
            }
            UNSEEN.remove(key);
            long start = Math.max(nextTick, now);
            if (++ticksOnSpread < STAGGERED_TICKS) {
                nextTick = start + BETWEEN_TICKS;
            }
            lastTickEnds = start + TICK;
            ticks.put(key, start);
        }
        Long start = ticks.get(key);
        if (start == null) {
            return 1;
        }
        if (passed(key, start)) {
            BookSounds.pencil();
        }
        return ClientConfig.reducedMotion() ? 1 : pencilStroke(now - start);
    }

    public static float pencilStroke(long millis) {
        if (millis < 90) {
            return Math.clamp(millis / 60F, 0, 1) / 3;
        }
        return Math.min(1, 1 / 3F + (millis - 90) / 90F * 2 / 3);
    }

    public float colour(String quest, float reached) {
        float shown = Math.min(reached, COLOURED.getOrDefault(quest, reached));
        if (shown == reached) {
            colouring.remove(quest);
            COLOURED.put(quest, reached);
        } else if (ClientConfig.reducedMotion()) {
            COLOURED.put(quest, reached);
            return reached;
        } else if (reading && now > lastTickEnds + BEFORE_COLOURING) {
            if (colouring.add(quest)) {
                BookSounds.colouring();
            }
            shown = Math.min(reached, shown + (now - before) / COLOURING);
            COLOURED.put(quest, shown);
        }
        return shown;
    }

    public void pick(String quest, String reward, String option) {
        if (!option.equals(picks.computeIfAbsent(quest, id -> new HashMap<>()).put(reward, option))) {
            BookSounds.pencil();
        }
    }

    public Map<String, String> picks(String quest) {
        return picks.getOrDefault(quest, Map.of());
    }

    public void press(String quest) {
        seals.put(quest, new Seal(now, 0));
        BookSounds.sealCracks();
    }

    public long pressedFor(String quest) {
        return seals.containsKey(quest) ? now - seals.get(quest).pressed : -1;
    }

    public long brokenFor(String quest, boolean claimed) {
        if (claimed) {
            picks.remove(quest);
        }
        Seal seal = seals.get(quest);
        if (seal == null) {
            return claimed ? Long.MAX_VALUE : -1;
        }
        if (!claimed) {
            if (seal.broken != 0 || now - seal.pressed > PATIENCE) {
                seals.remove(quest);
            }
            return -1;
        }
        if (ClientConfig.reducedMotion()) {
            return Long.MAX_VALUE;
        }
        if (seal.broken == 0) {
            seal = new Seal(seal.pressed, Math.max(now, seal.pressed + SPLIT));
            seals.put(quest, seal);
        }
        return now - seal.broken;
    }

    public boolean brokePast(String quest, long millis) {
        Seal seal = seals.get(quest);
        return seal != null && seal.broken != 0 && passed(quest + millis, seal.broken + millis);
    }
}
