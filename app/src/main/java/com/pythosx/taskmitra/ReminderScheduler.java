package com.pythosx.taskmitra;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.util.List;

public class ReminderScheduler {

    private static final int BASE_ID = 7000;

    public static void schedule(Context context, Task task) {
        long trigger = task.due - (5 * 60 * 1000L);

        if (trigger <= System.currentTimeMillis()) {
            return;
        }

        AlarmManager alarm =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("task_id", task.id);
        intent.putExtra("title", task.title);

        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                alarmId(task.id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        alarm.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                trigger,
                pi
        );
    }

    public static void cancel(Context context, Task task) {
        AlarmManager alarm =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        Intent intent = new Intent(context, ReminderReceiver.class);

        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                alarmId(task.id),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        alarm.cancel(pi);
    }

    public static void rescheduleAll(Context context) {
        List<Task> tasks = TaskStore.load(context);

        for (Task task : tasks) {
            if (!task.done && task.due > System.currentTimeMillis()) {
                schedule(context, task);
            }
        }
    }

    private static int alarmId(long id) {
        return BASE_ID + (int) (id % 100000);
    }
}
