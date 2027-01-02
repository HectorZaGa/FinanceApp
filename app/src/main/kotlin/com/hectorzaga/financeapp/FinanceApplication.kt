// SPDX-License-Identifier: GPL-3.0-only

package com.hectorzaga.financeapp

import android.app.Application
import com.hectorzaga.financeapp.data.local.FinanceDatabase
import com.hectorzaga.financeapp.data.preferences.LocalPreferencesStore
import com.hectorzaga.financeapp.data.remote.WorkerSyncClient
import com.hectorzaga.financeapp.data.repository.LocalFinanceRepository
import com.hectorzaga.financeapp.domain.repository.FinanceRepository
import com.hectorzaga.financeapp.notifications.RecurringReminderScheduler

class FinanceApplication : Application() {

    lateinit var database: FinanceDatabase
        private set

    lateinit var preferences: LocalPreferencesStore
        private set

    lateinit var repository: FinanceRepository
        private set

    lateinit var syncClient: WorkerSyncClient
        private set

    override fun onCreate() {
        super.onCreate()
        database = FinanceDatabase.getInstance(this)
        preferences = LocalPreferencesStore(this)
        repository = LocalFinanceRepository(database)
        syncClient = WorkerSyncClient()
        RecurringReminderScheduler.scheduleDaily(this)
    }
}
