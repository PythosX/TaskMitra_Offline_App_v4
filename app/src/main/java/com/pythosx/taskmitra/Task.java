package com.pythosx.taskmitra;

public class Task {
    public long id;
    public String title;
    public long due;
    public boolean done;

    public Task(long id, String title, long due, boolean done) {
        this.id = id;
        this.title = title;
        this.due = due;
        this.done = done;
    }
}
