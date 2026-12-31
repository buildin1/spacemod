package dev.stellarindustries.core.anim;

/**
 * Something loose that follows a movement by itself: an aerial, a hose, a tail, the needle of a gauge. Solved exactly, so it does
 * the same at every frame rate and can never blow up.
 */
public final class Spring {
    private final double perSecond;
    private final double damping;
    private double at;
    private double speed;
    private double before;

    /**
     * @param perSecond how often it swings in a second
     * @param damping   0 swings for ever, 1 comes to rest without swinging; below 1
     */
    public Spring(double perSecond, double damping) {
        this.perSecond = perSecond;
        this.damping = Math.clamp(damping, 0, 0.99);
    }

    public void put(double at) {
        this.at = before = at;
        speed = 0;
    }

    /** A sudden push, in units a second. */
    public void push(double speed) {
        this.speed += speed;
    }

    /** One tick towards a target. */
    public void tick(double target) {
        tick(target, 1);
    }

    /**
     * One tick for something that hangs. In weak gravity it swings more slowly and for longer, as a pendulum does.
     *
     * @param gravity 1 on Earth
     */
    public void tick(double target, double gravity) {
        before = at;
        double slow = Math.sqrt(Math.max(gravity, 0.02));
        double w = perSecond * 2 * Math.PI * slow, d = damping * w, f = w * Math.sqrt(1 - damping * damping), dt = 0.05;
        double x = at - target, c = Math.cos(f * dt), s = Math.sin(f * dt), e = Math.exp(-d * dt);
        double b = (speed + d * x) / f;
        at = target + e * (x * c + b * s);
        speed = e * (speed * c - (d * b + f * x) * s);
    }

    public double at(float partial) {
        return before + (at - before) * partial;
    }

    public double speed() {
        return speed;
    }
}
