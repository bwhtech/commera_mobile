package com.commera.mobile.data

import android.content.Context
import com.commera.mobile.core.networking.StoreHttp
import java.io.File

private var shared: StoreHttp? = null

@Synchronized
fun sharedStoreHttp(context: Context): StoreHttp =
    shared ?: StoreHttp(File(context.cacheDir, "store_responses")).also { shared = it }
