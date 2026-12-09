package com.emi.widgets

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class BatterySampleWorker(
    context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        SystemStatusHelper.readSystemStatus(applicationContext)
        DigitalClockControlsWidgetProvider.updateAllWidgets(applicationContext)
        BatteryWaveWidgetProvider.updateAllWidgets(applicationContext)
        return Result.success()
    }
}
