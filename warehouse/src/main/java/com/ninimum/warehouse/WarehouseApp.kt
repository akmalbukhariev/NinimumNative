package com.ninimum.warehouse

import android.app.Application
import uz.ninimum.shared.NinimumApi
import uz.ninimum.shared.createApi
import uz.ninimum.shared.warehouse.WarehouseService

/** One server client, the warehouse calls and the saved settings for the whole app. */
class WarehouseApp : Application() {
    lateinit var api: NinimumApi
        private set
    lateinit var warehouse: WarehouseService
        private set
    lateinit var store: WarehouseStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = WarehouseStore(this)
        api = createApi()
        api.token = store.token
        warehouse = WarehouseService(api)
        warehouse.onSessionEnded = { Session.ended() }
    }

    companion object {
        lateinit var instance: WarehouseApp
            private set
    }
}
