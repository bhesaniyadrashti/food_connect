package com.foodconnect.app.services;

import android.annotation.SuppressLint;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import com.foodconnect.app.repositories.UrgentExpiryCoordinator;

import java.util.concurrent.TimeUnit;

/**
 * Free-tier-compatible Android JobScheduler background service running every 15 minutes
 * (when network is available) to detect expiring-soon, urgent, critical, and expired
 * donations in Cloud Firestore without requiring paid Cloud Scheduler / Blaze billing.
 */
@SuppressLint("SpecifyJobSchedulerIdRange")
public class ExpiryMonitorJobService extends JobService {

    private static final int JOB_ID = 44091;

    public static void schedulePeriodicCheck(Context context) {
        if (context == null) {
            return;
        }
        JobScheduler scheduler = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (scheduler == null) {
            return;
        }
        ComponentName component = new ComponentName(context, ExpiryMonitorJobService.class);
        JobInfo jobInfo = new JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(TimeUnit.MINUTES.toMillis(15))
                .setPersisted(false)
                .build();
        scheduler.schedule(jobInfo);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        UrgentExpiryCoordinator coordinator = new UrgentExpiryCoordinator();
        coordinator.scanActiveDonationsOnce();
        jobFinished(params, false);
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
