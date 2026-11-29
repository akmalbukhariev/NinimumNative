package com.ninimum.delivery

import android.app.Application
import uz.ninimum.shared.NinimumApi
import uz.ninimum.shared.createApi
import uz.ninimum.shared.delivery.DeliveryService

/** One server client, one courier service and the saved settings for the whole app (also used by the tracking service). */
class CourierApp : Application() {
    lateinit var api: NinimumApi
        private set
    lateinit var delivery: DeliveryService
        private set
    lateinit var store: CourierStore
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = CourierStore(this)
        api = createApi()
        // The saved token is used right away, so the tracking service can upload even before a screen opens.
        api.token = store.token
        delivery = DeliveryService(api)
        delivery.onSessionReplaced = { Courier.sessionReplaced(this) }
    }

    companion object {
        lateinit var instance: CourierApp
            private set
    }
}
