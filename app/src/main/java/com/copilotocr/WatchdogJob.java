package com.copilotocr;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Every ~15 minutes: if the reader was switched off, turn it back on (needs the one-time ADB grant). */
public class WatchdogJob extends JobService {
    @Override public boolean onStartJob(JobParameters params) {
        KeepAlive.repair(this);
        return false;
    }

    @Override public boolean onStopJob(JobParameters params) { return false; }
}
