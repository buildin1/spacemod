package dev.stellarindustries.core.anim;

import java.util.function.Consumer;

/** Where a clip that is being played has got to. It can stop, run backwards, run faster and be skipped. */
public final class Playhead {
    private final Clip clip;
    private double time;
    private double before;
    private double speed = 1;
    private boolean paused;

    public Playhead(Clip clip) {
        this.clip = clip;
    }

    public Clip clip() {
        return clip;
    }

    /** Backwards when negative. */
    public Playhead speed(double speed) {
        this.speed = speed;
        return this;
    }

    public void pause(boolean paused) {
        this.paused = paused;
    }

    /** Puts the head somewhere, without the cues in between. */
    public void seek(double time) {
        this.time = this.before = clip.wrap(time);
    }

    /** To the end at once. What has to happen on the way still happens. */
    public void skip(Consumer<Clip.Cue> cues) {
        if (!clip.loop()) {
            double from = time;
            time = before = speed < 0 ? 0 : clip.length();
            tell(from, time, cues);
        }
    }

    /** Moves on by some ticks and tells of every cue that was passed, each exactly once. */
    public void advance(double ticks, Consumer<Clip.Cue> cues) {
        before = time;
        if (paused || done()) {
            return;
        }
        double to = time + ticks * speed;
        if (!clip.loop()) {
            to = Math.clamp(to, 0, clip.length());
            tell(time, to, cues);
            time = to;
            return;
        }
        while (to >= clip.length()) {
            tell(time, clip.length(), cues);
            time = before = 0;
            to -= clip.length();
        }
        while (to < 0) {
            tell(time, 0, cues);
            time = before = clip.length();
            to += clip.length();
        }
        tell(time, to, cues);
        time = to;
    }

    private void tell(double from, double to, Consumer<Clip.Cue> cues) {
        boolean last = to == clip.length() && to > from;
        for (Clip.Cue cue : clip.cues()) {
            if (to > from ? cue.at() >= from && (cue.at() < to || last && cue.at() == to) : cue.at() < from && cue.at() >= to) {
                cues.accept(cue);
            }
        }
    }

    /** Smooth between two ticks. */
    public double time(float partial) {
        return before + (time - before) * partial;
    }

    public boolean done() {
        return !clip.loop() && (speed < 0 ? time <= 0 : time >= clip.length());
    }
}
