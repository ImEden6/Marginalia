package com.mervyn.marginalia.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Draft {

    public record Place(int spread, boolean right, int index) {

        private List<String> path() {
            return List.of("spreads", String.valueOf(spread), right ? "right" : "left", String.valueOf(index));
        }
    }

    public static final List<String> QUESTS = List.of("quests");
    public static final int NEW = 0;

    private static final int MOST_STEPS = 100;
    private static final int SUFFIXES = (int) Math.pow(Character.MAX_RADIX, 4);
    private static final int SMALLEST_SUFFIX = SUFFIXES / Character.MAX_RADIX;

    private final Deque<JsonObject> undo = new ArrayDeque<>();
    private final Deque<JsonObject> redo = new ArrayDeque<>();
    private JsonObject json;
    private JsonObject saved;
    private Object lastStep;
    private int basedOn = NEW;
    private Runnable onStep = () -> {
    };

    public Draft(JsonObject fresh) {
        json = fresh;
        saved = new JsonObject();
    }

    public Draft(String source) {
        json = new JsonObject();
        rebase(source);
        json = saved;
    }

    public void onStep(Runnable onStep) {
        this.onStep = onStep;
    }

    public boolean isNew() {
        return basedOn == NEW;
    }

    public JsonObject json() {
        return json;
    }

    public boolean isSaved() {
        return json == saved;
    }

    public void rebase(String source) {
        saved = JsonParser.parseString(source).getAsJsonObject();
        basedOn = source.hashCode();
        show(json);
    }

    // JsonObject.equals ignores the order of the fields, and the order of objectives and rewards matters.
    private static boolean isSame(JsonObject one, JsonObject other) {
        return one.toString().equals(other.toString());
    }

    private void show(JsonObject next) {
        json = isSame(next, saved) ? saved : next;
    }

    public int basedOn() {
        return basedOn;
    }

    private void change(Object step, Consumer<JsonObject> edit) {
        JsonObject changed = json.deepCopy();
        edit.accept(changed);
        if (isSame(changed, json)) {
            return;
        }
        if (step == null || !step.equals(lastStep)) {
            undo.push(json);
            if (undo.size() > MOST_STEPS) {
                undo.removeLast();
            }
            onStep.run();
        }
        redo.clear();
        show(changed);
        lastStep = step;
    }

    public void endStep() {
        lastStep = null;
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void undo() {
        step(undo, redo);
    }

    public void redo() {
        step(redo, undo);
    }

    private void step(Deque<JsonObject> from, Deque<JsonObject> to) {
        if (!from.isEmpty()) {
            to.push(json);
            show(from.pop());
            endStep();
        }
    }

    private static JsonElement find(JsonElement json, List<String> path) {
        for (String step : path) {
            json = switch (json) {
                case JsonArray array -> array.get(Integer.parseInt(step));
                case JsonObject object -> object.get(step);
                case null, default -> null;
            };
        }
        return json;
    }

    private static void put(JsonObject json, List<String> path, JsonElement value) {
        String step = path.getFirst();
        if (path.size() == 1) {
            if (value == null) {
                json.remove(step);
            } else {
                json.add(step, value);
            }
            return;
        }
        JsonObject inside = json.get(step) instanceof JsonObject object ? object : new JsonObject();
        put(inside, path.subList(1, path.size()), value);
        put(json, List.of(step), inside.isEmpty() ? null : inside);
    }

    public static List<String> join(List<String> path, String... more) {
        return Stream.concat(path.stream(), Stream.of(more)).toList();
    }

    public JsonElement get(List<String> path) {
        return find(json, path);
    }

    public Set<String> names(List<String> in) {
        return names(json, in);
    }

    private static Set<String> names(JsonObject json, List<String> in) {
        return switch (find(json, in)) {
            case JsonObject object -> object.keySet();
            case JsonArray array -> array.asList().stream().map(JsonElement::getAsString).collect(Collectors.toCollection(LinkedHashSet::new));
            case null, default -> Set.of();
        };
    }

    public String freeName(List<String> in, String start) {
        return Stream.generate(() -> start + "_" + Integer.toString(ThreadLocalRandom.current().nextInt(SMALLEST_SUFFIX, SUFFIXES), Character.MAX_RADIX))
                .filter(name -> !names(in).contains(name) && !names(saved, in).contains(name))
                .findFirst().orElseThrow();
    }

    public void set(List<String> path, List<String> field, JsonElement value) {
        set(path, field, value, List.of());
    }

    public void set(List<String> path, List<String> field, JsonElement value, List<String> insteadOf) {
        change(List.of(path, field), json -> {
            JsonObject inside = find(json, path).getAsJsonObject();
            put(inside, field, value);
            if (value != null && !insteadOf.isEmpty()) {
                put(inside, insteadOf, null);
            }
        });
    }

    public void add(List<String> path, String list, String name, JsonObject entry) {
        change(null, json -> put(find(json, path).getAsJsonObject(), List.of(list, name), entry));
    }

    public void remove(List<String> in, String name) {
        change(null, json -> {
            if (find(json, in) instanceof JsonArray array) {
                array.remove(new JsonPrimitive(name));
            } else {
                find(json, in).getAsJsonObject().remove(name);
            }
        });
    }

    public void append(List<String> in, String name) {
        change(null, json -> find(json, in).getAsJsonArray().add(name));
    }

    public void replaceEverywhere(List<String> in, String from, String to) {
        Stream.of(undo.stream(), redo.stream(), Stream.of(json)).flatMap(all -> all).forEach(state -> {
            if (find(state, in) instanceof JsonArray array) {
                array.asList().replaceAll(name -> name.equals(new JsonPrimitive(from)) ? new JsonPrimitive(to) : name);
            }
        });
    }

    public void raise(List<String> in, String name) {
        change(null, json -> {
            if (find(json, in) instanceof JsonArray array) {
                int index = array.asList().indexOf(new JsonPrimitive(name));
                if (index > 0) {
                    Collections.swap(array.asList(), index, index - 1);
                }
                return;
            }
            JsonObject list = find(json, in).getAsJsonObject();
            List<String> names = new ArrayList<>(list.keySet());
            int index = names.indexOf(name);
            if (index > 0) {
                Collections.swap(names, index, index - 1);
                names.forEach(moved -> list.add(moved, list.remove(moved)));
            }
        });
    }

    private static JsonArray spreads(JsonObject json) {
        return json.getAsJsonArray("spreads");
    }

    private static JsonArray widgets(JsonObject json, int spread, boolean right) {
        JsonObject pages = spreads(json).get(spread).getAsJsonObject();
        String side = right ? "right" : "left";
        if (!pages.has(side)) {
            pages.add(side, new JsonArray());
        }
        return pages.getAsJsonArray(side);
    }

    private static void insert(JsonArray array, int index, JsonElement element) {
        array.asList().add(Math.min(index, array.size()), element);
    }

    public int spreads() {
        return spreads(json).size();
    }

    public String spreadId(int spread) {
        return spreads(json).get(spread).getAsJsonObject().get("id").getAsString();
    }

    private JsonArray page(int spread, boolean right) {
        JsonElement page = spreads(json).get(spread).getAsJsonObject().get(right ? "right" : "left");
        return page == null ? new JsonArray() : page.getAsJsonArray();
    }

    public int count(int spread, boolean right) {
        return page(spread, right).size();
    }

    public JsonObject widget(Place place) {
        return page(place.spread, place.right).get(place.index).getAsJsonObject().deepCopy();
    }

    public boolean has(Place place) {
        return place.spread < spreads() && place.index < count(place.spread, place.right);
    }

    public List<String> settings(Place place) {
        JsonObject widget = get(place.path()).getAsJsonObject();
        return showsQuest(widget) ? join(QUESTS, quest(widget)) : place.path();
    }

    private static boolean showsQuest(JsonObject widget) {
        return widget.get("type").getAsString().equals(Piece.QUEST.type());
    }

    private static String quest(JsonObject follower) {
        return follower.has("quest") ? follower.get("quest").getAsString() : null;
    }

    private static List<JsonObject> followers(JsonObject json, String quest) {
        return Stream.concat(spreads(json).asList().stream().map(JsonElement::getAsJsonObject), widgets(json).stream()).filter(follower -> quest.equals(quest(follower))).toList();
    }

    private static List<JsonObject> widgets(JsonObject json) {
        return spreads(json).asList().stream().map(JsonElement::getAsJsonObject)
                .flatMap(spread -> Stream.of("left", "right").map(spread::getAsJsonArray).filter(Objects::nonNull))
                .flatMap(page -> page.asList().stream()).map(JsonElement::getAsJsonObject).toList();
    }

    private static Set<String> shownQuests(JsonObject json) {
        return widgets(json).stream().filter(Draft::showsQuest).map(Draft::quest).collect(Collectors.toSet());
    }

    private static List<JsonObject> quests(JsonObject json) {
        return find(json, QUESTS) instanceof JsonObject quests ? quests.asMap().values().stream().map(JsonElement::getAsJsonObject).toList() : List.of();
    }

    public List<String> questsWithoutPage() {
        Set<String> shown = shownQuests(json);
        return names(QUESTS).stream().filter(quest -> !shown.contains(quest)).toList();
    }

    private void tearOut(Consumer<JsonObject> edit) {
        change(null, json -> {
            Set<String> gone = shownQuests(json);
            edit.accept(json);
            gone.removeAll(shownQuests(json));
            gone.forEach(name -> forget(json, name));
        });
    }

    private static void forget(JsonObject json, String quest) {
        put(json, join(QUESTS, quest), null);
        followers(json, quest).forEach(follower -> follower.remove("quest"));
        for (JsonObject other : quests(json)) {
            if (other.get("requires") instanceof JsonArray requires && requires.remove(new JsonPrimitive(quest))) {
                if (other.get("requires_count") instanceof JsonPrimitive count && count.isNumber() && count.getAsInt() > requires.size()) {
                    other.remove("requires_count");
                }
                if (requires.isEmpty()) {
                    other.remove("requires");
                }
            }
        }
    }

    public void renameQuest(String from, String to) {
        change(null, json -> {
            JsonObject quests = find(json, QUESTS).getAsJsonObject();
            for (String name : List.copyOf(quests.keySet())) {
                quests.add(name.equals(from) ? to : name, quests.remove(name));
            }
            followers(json, from).forEach(follower -> follower.addProperty("quest", to));
            for (JsonObject other : quests(json)) {
                if (other.get("requires") instanceof JsonArray requires) {
                    requires.asList().replaceAll(name -> name.equals(new JsonPrimitive(from)) ? new JsonPrimitive(to) : name);
                }
            }
        });
    }

    public void showQuest(Place place, String quest) {
        change(null, json -> {
            JsonObject widget = find(json, place.path()).getAsJsonObject();
            String before = quest(widget);
            widget.addProperty("quest", quest);
            if (!shownQuests(json).contains(before) && find(saved, join(QUESTS, before)) == null) {
                forget(json, before);
            }
        });
    }

    public void cut(Place place) {
        change(null, json -> widgets(json, place.spread, place.right).remove(place.index));
    }

    public void dropQuest(String quest) {
        if (questsWithoutPage().contains(quest)) {
            change(null, json -> forget(json, quest));
        }
    }

    public void insertQuest(Place place, JsonObject widget, JsonObject quest) {
        change(null, json -> {
            insert(widgets(json, place.spread, place.right), place.index, widget.deepCopy());
            put(json, join(QUESTS, quest(widget)), quest.deepCopy());
        });
    }

    public void insert(Place place, JsonObject widget) {
        change(null, json -> insert(widgets(json, place.spread, place.right), place.index, widget.deepCopy()));
    }

    public void remove(Place place) {
        tearOut(json -> widgets(json, place.spread, place.right).remove(place.index));
    }

    public Place move(Place from, Place to) {
        return move(from, to, null);
    }

    public Place move(Place from, Place to, JsonElement at) {
        boolean samePage = from.spread == to.spread && from.right == to.right;
        int size = count(to.spread, to.right) - (samePage ? 1 : 0);
        int index = Math.min(samePage && to.index > from.index ? to.index - 1 : to.index, size);
        change(null, json -> {
            JsonObject widget = widgets(json, from.spread, from.right).remove(from.index).getAsJsonObject();
            if (at != null) {
                widget.add("at", at);
            }
            insert(widgets(json, to.spread, to.right), index, widget);
        });
        return new Place(to.spread, to.right, index);
    }

    public void set(Place place, String field, JsonElement value) {
        set(place.path(), List.of(field), value);
    }

    public void replace(Place place, Object step, JsonObject widget) {
        change(step, json -> widgets(json, place.spread, place.right).set(place.index, widget));
    }

    public void addSpread(int index) {
        Set<String> taken = new HashSet<>();
        spreads(json).forEach(spread -> taken.add(spread.getAsJsonObject().get("id").getAsString()));
        int number = spreads() + 1;
        while (taken.contains("page_" + number)) {
            number++;
        }
        JsonObject spread = new JsonObject();
        spread.addProperty("id", "page_" + number);
        spread.add("left", new JsonArray());
        spread.add("right", new JsonArray());
        change(null, json -> insert(spreads(json), index, spread));
    }

    public void removeSpread(int index) {
        tearOut(json -> spreads(json).remove(index));
    }
}
