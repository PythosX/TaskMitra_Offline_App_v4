package com.pythosx.taskmitra;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.speech.tts.TextToSpeech;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import org.vosk.android.SpeechService;
import org.vosk.android.StorageService;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements RecognitionListener {

    private static final int MIC_REQUEST = 10;

    private TextView status;
    private TextView heard;
    private TextView taskList;
    private EditText commandInput;
    private Button voiceButton;

    private Model model;
    private SpeechService speechService;
    private TextToSpeech tts;

    private boolean recording = false;
    private final List<Task> tasks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        status = findViewById(R.id.status);
        heard = findViewById(R.id.heard);
        taskList = findViewById(R.id.taskList);
        commandInput = findViewById(R.id.commandInput);
        voiceButton = findViewById(R.id.voiceButton);

        tasks.addAll(TaskStore.load(this));

        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.ENGLISH);
                tts.setSpeechRate(0.9f);
            }
        });

        findViewById(R.id.runButton).setOnClickListener(v ->
                execute(commandInput.getText().toString())
        );

        findViewById(R.id.readButton).setOnClickListener(v -> readTasks());

        findViewById(R.id.clearButton).setOnClickListener(v -> {
            for (Task t : tasks) {
                if (t.done) {
                    ReminderScheduler.cancel(this, t);
                }
            }

            tasks.removeIf(t -> t.done);
            TaskStore.save(this, tasks);
            render();

            say("Completed tasks cleared.");
        });

        voiceButton.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    startListening();
                    return true;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    stopListening();
                    return true;
            }

            return true;
        });

        render();

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{Manifest.permission.RECORD_AUDIO},
                    MIC_REQUEST
            );
        }

        status.setText("LOADING OFFLINE VOICE MODEL...");
        loadModel();

        ReminderScheduler.rescheduleAll(this);
    }

    private void loadModel() {
        StorageService.unpack(
                this,
                "model",
                "model",
                loadedModel -> runOnUiThread(() -> {
                    model = loadedModel;
                    status.setText("OFFLINE READY");
                }),
                exception -> runOnUiThread(() ->
                        status.setText(
                                "MODEL ERROR: " + exception.getMessage()
                        )
                )
        );
    }

    private void startListening() {
        if (recording) return;

        if (model == null) {
            say("Offline voice model is still loading.");
            return;
        }

        try {
            Recognizer recognizer =
                    new Recognizer(model, 16000.0f);

            speechService =
                    new SpeechService(recognizer, 16000.0f);

            speechService.startListening(this);

            recording = true;
            voiceButton.setText("● LISTENING...");
            status.setText("OFFLINE LISTENING • NO INTERNET");

        } catch (Exception e) {
            say("Could not start offline voice recognition.");
        }
    }

    private void stopListening() {
        if (!recording) return;

        recording = false;

        if (speechService != null) {
            speechService.stop();
            speechService = null;
        }

        voiceButton.setText("HOLD TO TALK");
        status.setText("OFFLINE READY");
    }

    @Override
    public void onResult(String hypothesis) {
        processHypothesis(hypothesis);
    }

    @Override
    public void onFinalResult(String hypothesis) {
        processHypothesis(hypothesis);
    }

    @Override
    public void onPartialResult(String hypothesis) {
        // Keep the UI quiet while the user is speaking.
    }

    private void processHypothesis(String json) {
        try {
            JSONObject object = new JSONObject(json);
            String text = object.optString("text", "").trim();

            if (!text.isEmpty()) {
                heard.setText("You said: " + text);
                commandInput.setText(text);
                execute(text);
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onError(Exception e) {
        recording = false;
        voiceButton.setText("HOLD TO TALK");
        status.setText("VOICE ERROR: " + e.getMessage());
    }

    @Override
    public void onTimeout() {
        stopListening();
    }

    // COMMANDS

    private void execute(String raw) {
        if (raw == null || raw.trim().isEmpty()) return;

        String command = raw.trim();
        String lower = command.toLowerCase(Locale.ENGLISH);

        if (lower.equals("show my tasks")
                || lower.equals("list my tasks")
                || lower.equals("what are my tasks")
                || lower.equals("read my tasks")) {

            readTasks();
            return;
        }

        if (lower.equals("what is my next task")
                || lower.equals("what's my next task")
                || lower.equals("next task")) {

            nextTask();
            return;
        }

        if (lower.startsWith("complete task ")
                || lower.startsWith("finish task ")
                || lower.startsWith("done ")) {

            String query = command.substring(
                    command.indexOf(" ") + 1
            );

            if (lower.startsWith("complete task ")) {
                query = command.substring(14).trim();
            } else if (lower.startsWith("finish task ")) {
                query = command.substring(12).trim();
            } else if (lower.startsWith("done ")) {
                query = command.substring(5).trim();
            }

            complete(query);
            return;
        }

        if (lower.startsWith("delete task ")
                || lower.startsWith("remove task ")) {

            String query;

            if (lower.startsWith("delete task ")) {
                query = command.substring(12).trim();
            } else {
                query = command.substring(12).trim();
            }

            delete(query);
            return;
        }

        String body = null;

        String[] prefixes = {
                "add task ",
                "create task ",
                "new task ",
                "remind me to ",
                "remind me ",
                "remember to "
        };

        for (String prefix : prefixes) {
            if (lower.startsWith(prefix)) {
                body = command.substring(prefix.length()).trim();
                break;
            }
        }

        if (body == null && lower.matches(".*\\bat\\s+\\d{1,2}.*")) {
            body = command;
        }

        if (body != null) {
            addTask(body);
            return;
        }

        say("Command not understood.");
    }

    private void addTask(String body) {
        ParsedTime parsed = parseTime(body);

        Task task = new Task(
                System.currentTimeMillis(),
                parsed.title,
                parsed.due,
                false
        );

        tasks.add(task);
        TaskStore.save(this, tasks);

        ReminderScheduler.schedule(this, task);

        render();

        say(
                "Added " + task.title +
                ". Reminder is five minutes before the task."
        );
    }

    private ParsedTime parseTime(String body) {
        String title = body.trim();

        long now = System.currentTimeMillis();
        long due = now;

        java.util.Calendar calendar =
                java.util.Calendar.getInstance();

        calendar.setTimeInMillis(now);
        calendar.set(java.util.Calendar.SECOND, 0);
        calendar.set(java.util.Calendar.MILLISECOND, 0);

        boolean tomorrow = title.toLowerCase().contains("tomorrow");

        if (tomorrow) {
            calendar.add(java.util.Calendar.DAY_OF_MONTH, 1);
            title = title.replaceAll("(?i)tomorrow", "").trim();
        }

        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile(
                        "(?i)\\bat\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?"
                ).matcher(title);

        if (matcher.find()) {
            int hour = Integer.parseInt(matcher.group(1));
            int minute = matcher.group(2) == null
                    ? 0
                    : Integer.parseInt(matcher.group(2));

            String ap = matcher.group(3);

            if (ap != null) {
                if (ap.equalsIgnoreCase("pm") && hour < 12) hour += 12;
                if (ap.equalsIgnoreCase("am") && hour == 12) hour = 0;
            }

            calendar.set(
                    java.util.Calendar.HOUR_OF_DAY,
                    hour
            );
            calendar.set(
                    java.util.Calendar.MINUTE,
                    minute
            );

            title = title.replace(matcher.group(), "").trim();

            if (!tomorrow &&
                    calendar.getTimeInMillis() <= now) {
                calendar.add(
                        java.util.Calendar.DAY_OF_MONTH,
                        1
                );
            }

            due = calendar.getTimeInMillis();

        } else {
            calendar.set(
                    java.util.Calendar.HOUR_OF_DAY,
                    9
            );
            calendar.set(
                    java.util.Calendar.MINUTE,
                    0
            );

            if (calendar.getTimeInMillis() <= now) {
                calendar.add(
                        java.util.Calendar.DAY_OF_MONTH,
                        1
                );
            }

            due = calendar.getTimeInMillis();
        }

        title = title
                .replaceAll("\\s+", " ")
                .trim();

        if (title.isEmpty()) {
            title = "Untitled task";
        }

        return new ParsedTime(title, due);
    }

    private void complete(String query) {
        Task task = find(query);

        if (task == null) {
            say("I could not find that task.");
            return;
        }

        task.done = true;

        ReminderScheduler.cancel(this, task);
        TaskStore.save(this, tasks);
        render();

        say("Completed " + task.title + ".");
    }

    private void delete(String query) {
        Task task = find(query);

        if (task == null) {
            say("I could not find that task.");
            return;
        }

        ReminderScheduler.cancel(this, task);
        tasks.remove(task);

        TaskStore.save(this, tasks);
        render();

        say("Deleted " + task.title + ".");
    }

    private Task find(String query) {
        String q = query.toLowerCase(Locale.ENGLISH);

        for (Task task : tasks) {
            if (!task.done &&
                    task.title.toLowerCase(Locale.ENGLISH).contains(q)) {
                return task;
            }
        }

        return null;
    }

    private void nextTask() {
        Task next = null;

        for (Task task : tasks) {
            if (!task.done &&
                    task.due > System.currentTimeMillis()) {

                if (next == null || task.due < next.due) {
                    next = task;
                }
            }
        }

        if (next == null) {
            say("You have no upcoming tasks.");
        } else {
            say(
                    "Your next task is " +
                    next.title +
                    ", " +
                    format(next.due)
            );
        }
    }

    private void readTasks() {
        StringBuilder message = new StringBuilder();

        int count = 0;

        for (Task task : tasks) {
            if (!task.done) {
                count++;

                message.append(count)
                        .append(". ")
                        .append(task.title)
                        .append(", ")
                        .append(format(task.due))
                        .append(". ");
            }
        }

        if (count == 0) {
            say("You have no pending tasks.");
            return;
        }

        say(
                "You have " +
                count +
                " pending tasks. " +
                message
        );
    }

    private String format(long time) {
        return DateFormat
                .getDateTimeInstance(
                        DateFormat.SHORT,
                        DateFormat.SHORT,
                        Locale.getDefault()
                )
                .format(new Date(time));
    }

    private void render() {
        StringBuilder text = new StringBuilder();

        if (tasks.isEmpty()) {
            taskList.setText("NO TASKS IN DATABASE");
            return;
        }

        for (Task task : tasks) {
            text.append(
                    task.done ? "[DONE] " : "[TODO] "
            );

            text.append(task.title)
                    .append("\n")
                    .append(format(task.due))
                    .append("\n\n");
        }

        taskList.setText(text.toString());
    }

    private void say(String text) {
        status.setText(text);

        if (tts != null) {
            tts.speak(
                    text,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "taskmitra"
            );
        }
    }

    @Override
    protected void onDestroy() {
        if (speechService != null) {
            speechService.stop();
            speechService.shutdown();
        }

        if (model != null) {
            model.close();
        }

        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }

        super.onDestroy();
    }

    private static class ParsedTime {
        String title;
        long due;

        ParsedTime(String title, long due) {
            this.title = title;
            this.due = due;
        }
    }
}
