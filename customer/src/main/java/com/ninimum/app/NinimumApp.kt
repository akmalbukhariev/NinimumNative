package com.ninimum.app

import android.app.Application
import uz.ninimum.shared.AuthService
import uz.ninimum.shared.NinimumApi
import uz.ninimum.shared.ShopService
import uz.ninimum.shared.createApi

/** One API client and session for the whole app. */
class NinimumApp : Application() {
    lateinit var api: NinimumApi; private set
    lateinit var auth: AuthService; private set
    lateinit var session: Session; private set
    lateinit var shop: ShopService; private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        api = createApi()
        auth = AuthService(api)
        shop = ShopService(api)
        session = Session(this)
    }

    companion object { lateinit var instance: NinimumApp; private set }
}
