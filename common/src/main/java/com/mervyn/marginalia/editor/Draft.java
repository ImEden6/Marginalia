package com.mervyn.marginalia.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

public class Draft {

    public record Place(int spread, boolean right, int index) {
    }

    private static final int MOST_STEPS = 100;

    private final Deque<JsonObject> undo = new ArrayDeque<>();
    private final Deque<JsonObject> redo = new ArrayDeque<>();
    private JsonObject json;
    private JsonObject saved;
    private Object lastStep;
    private int basedOn;

    public Draft(String source) {
        rebase(source);
        json = saved;
    }

    public JsonObject json() {
        return json;
    }

    public boolean isSaved() {
        return json.equals(saved);
    }

    public void rebase(String source) {
        saved = JsonParser.parseString(source).getAsJsonObject();
        basedOn = source.hashCode();
    }

    public int basedOn() {
        return basedOn;
    }

    private void change(Object step, Consumer<JsonObject> edit) {
        JsonObject changed = json.deepCopy();
        edit.accept(changed);
        if (changed.equals(json)) {
            return;
        }
        if (step == null || !step.equals(lastStep)) {
            undo.push(json);
            if (undo.size() > MOST_STEPS) {
                undo.removeLast();
            }
        }
        redo.clear();
        json = changed;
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
            json = from.pop();
            endStep();
        }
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

    public Set<String> quests() {
        JsonElement quests = json.get("quests");
        return quests == null ? Set.of() : quests.getAsJsonObject().keySet();
    }

    public void insert(Place place, JsonObject widget) {
        change(null, json -> insert(widgets(json, place.spread, place.right), place.index, widget.deepCopy()));
    }

    public void remove(Place place) {
        change(null, json -> widgets(json, place.spread, place.right).remove(place.index));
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
        change(place + field, json -> {
            JsonObject widget = widgets(json, place.spread, place.right).get(place.index).getAsJsonObject();
            if (value == null) {
                widget.remove(field);
            } else {
                widget.add(field, value);
            }
        });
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
        change(null, json -> spreads(json).remove(index));
    }
}
