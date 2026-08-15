package com.pythosx.taskmitra;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class TaskStore {
    private static final String PREF = "taskmitra_tasks";
    private static final String KEY = "tasks";

    public static List<Task> load(Context context) {
        List<Task> result = new ArrayList<>();

        String raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getString(KEY, "[]");

        try {
            JSONArray array = new JSONArray(raw);

            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);

                result.add(new Task(
                        o.getLong("id"),
                        o.getString("title"),
                        o.getLong("due"),
                        o.getBoolean("done")
                ));
            }
        } catch (Exception ignored) {}

        return result;
    }

    public static void save(Context context, List<Task> tasks) {
        JSONArray array = new JSONArray();

        try {
            for (Task t : tasks) {
                JSONObject o = new JSONObject();

                o.put("id", t.id);
                o.put("title", t.title);
                o.put("due", t.due);
                o.put("done", t.done);

                array.put(o);
            }
        } catch (Exception ignored) {}

        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY, array.toString())
                .apply();
    }
}
