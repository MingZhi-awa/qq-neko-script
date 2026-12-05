package com.maoyu.qqneko.plugin;

import com.maoyu.qqneko.core.Neko;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 定时器：timer.every(3000, "tick") / timer.after(1000, "once") / timer.clear(id)。
 * 任务是脚本里的函数名，回调在自己的作用域里跑。
 */
public class TimerX {

    private final ScriptHost host;
    private final ScheduledExecutorService pool;
    private final Map<Integer, Future<?>> tasks = new ConcurrentHashMap<>();
    private final AtomicInteger seq = new AtomicInteger(1);

    public TimerX(ScriptHost host) {
        this.host = host;
        this.pool = Executors.newScheduledThreadPool(2, r -> {
            Thread t = new Thread(r, "neko-timer-" + host.id());
            t.setDaemon(true);
            return t;
        });
    }

    public int every(final long ms, final String fn) {
        return schedule(ms, ms, fn);
    }

    public int after(final long ms, final String fn) {
        return schedule(ms, -1, fn);
    }

    private int schedule(long delay, final long period, final String fn) {
        final int id = seq.getAndIncrement();
        try {
            Future<?> f;
            Runnable r = new Runnable() {
                @Override
                public void run() {
                    if (period < 0) {
                        tasks.remove(id);
                    }
                    host.invoke(fn);
                }
            };
            f = period < 0
                    ? pool.schedule(r, delay, TimeUnit.MILLISECONDS)
                    : pool.scheduleAtFixedRate(r, delay, period, TimeUnit.MILLISECONDS);
            tasks.put(id, f);
        } catch (Throwable t) {
            Neko.log("[" + host.id() + "] timer error: " + t);
        }
        return id;
    }

    public void clear(int id) {
        Future<?> f = tasks.remove(id);
        if (f != null) {
            f.cancel(false);
        }
    }

    public void clearAll() {
        for (Future<?> f : tasks.values()) {
            f.cancel(false);
        }
        tasks.clear();
    }
}
