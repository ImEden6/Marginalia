package com.mervyn.marginalia.data;

import com.google.gson.JsonObject;

import java.util.List;
import java.util.function.UnaryOperator;

public class Schema {

    private static final List<UnaryOperator<JsonObject>> UPGRADES = List.of();
    public static final int VERSION = UPGRADES.size() + 1;

    public static JsonObject upgrade(JsonObject json) {
        if (!json.has("schema_version")) {
            throw new IllegalArgumentException("schema_version is missing");
        }
        int version = json.get("schema_version").getAsInt();
        if (version < 1 || version > VERSION) {
            throw new IllegalArgumentException("schema_version " + version + " is not supported, this version of the mod reads up to " + VERSION);
        }
        for (UnaryOperator<JsonObject> upgrade : UPGRADES.subList(version - 1, UPGRADES.size())) {
            json = upgrade.apply(json);
        }
        json.addProperty("schema_version", VERSION);
        return json;
    }
}
