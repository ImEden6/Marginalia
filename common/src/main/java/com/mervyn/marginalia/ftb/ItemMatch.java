package com.mervyn.marginalia.ftb;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record ItemMatch(Set<String> items, String id, boolean understood, boolean hasData) {

    private static final String MISSING = "ftbquests:missing_item";
    private static final String FILTER = "ftbfiltersystem:filter";
    private static final String OLD_FILTERS = "itemfilters:";

    private record Call(String name, String inside) {
    }

    public static ItemMatch read(JsonElement item) {
        if (!(item instanceof JsonObject stack)) {
            String id = item == null ? "" : item.getAsString().replaceFirst("^\\d+x? ", "");
            return new ItemMatch(Set.of(id), id, true, false);
        }
        String id = LooseJson.string(stack, "id");
        JsonObject data = LooseJson.object(stack, stack.has("components") ? "components" : "tag");
        if (data.has(MISSING)) {
            JsonObject original = new JsonObject();
            original.addProperty("id", LooseJson.string(data, MISSING).replaceFirst("^\\d+x? ", ""));
            original.add("components", LooseJson.object(data, "ftbquests:missing_item_data"));
            return read(original);
        }
        if (data.has(FILTER)) {
            return filtered(id, choices(LooseJson.string(data, FILTER)));
        }
        if (id.startsWith(OLD_FILTERS)) {
            return filtered(id, oldChoices(id.substring(OLD_FILTERS.length()), data));
        }
        return new ItemMatch(Set.of(id), id, true, data.keySet().stream().anyMatch(key -> !key.equals("Damage")));
    }

    private static ItemMatch filtered(String id, List<String> choices) {
        return new ItemMatch(choices == null ? Set.of() : new LinkedHashSet<>(choices), id, choices != null, false);
    }

    private static List<String> oldChoices(String kind, JsonObject data) {
        return switch (kind) {
            case "tag" -> List.of("#" + LooseJson.string(data, "value"));
            case "or" -> {
                List<String> choices = new ArrayList<>();
                for (JsonElement item : data.get("items") instanceof JsonArray items ? items : new JsonArray()) {
                    ItemMatch inside = read(item);
                    if (!inside.understood) {
                        yield null;
                    }
                    choices.addAll(inside.items);
                }
                yield choices;
            }
            default -> null;
        };
    }

    private static List<String> choices(String filter) {
        List<Call> calls = calls(filter);
        return calls.size() == 1 ? choices(calls.getFirst()) : null;
    }

    private static List<String> choices(Call call) {
        return switch (call.name) {
            case "item" -> List.of(call.inside);
            case "item_tag" -> List.of("#" + call.inside);
            case "and" -> choices(call.inside);
            case "or" -> {
                List<String> choices = new ArrayList<>();
                for (Call inside : calls(call.inside)) {
                    List<String> more = choices(inside);
                    if (more == null) {
                        yield null;
                    }
                    choices.addAll(more);
                }
                yield choices;
            }
            default -> null;
        };
    }

    private static List<Call> calls(String filter) {
        List<Call> calls = new ArrayList<>();
        int at = 0;
        while (filter.indexOf('(', at) >= 0) {
            int open = filter.indexOf('(', at);
            int depth = 1;
            int close = open + 1;
            while (close < filter.length() && depth > 0) {
                depth += filter.charAt(close) == '(' ? 1 : filter.charAt(close) == ')' ? -1 : 0;
                close++;
            }
            calls.add(new Call(filter.substring(at, open).strip(), filter.substring(open + 1, close - (depth == 0 ? 1 : 0))));
            at = close;
        }
        return calls;
    }
}
