package io.initialcode.logdropandroiddemoapp

import android.app.Application
import io.initialcode.logdropandroiddemoapp.utils.CashAppRouter
import io.initialcode.logdropandroiddemoapp.utils.DemoControls
import io.initialcode.logdropandroiddemoapp.utils.DemoImageCache
import io.logdrop.sdk.LogDrop
import io.logdrop.sdk.LogDropConfig
import org.json.JSONObject

class LogDropAndroidDemoApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Register activity lifecycle callbacks for session/push tracking
        LogDrop.registerActivityLifecycleCallback(this)

        val configBuilder = LogDropConfig.Builder()
            .logcatEnabled(true)
            // Every screen is a Compose screen inside LoginActivity or HomeActivity and is named with
            // LogDrop.trackScreen (see utils/ScreenTracking.kt). Automatic tracking would only add the
            // Activity class names, which do not exist on iOS and would split the screen data.
            .automaticScreenTracking(false)
            .pushDeeplinkHandler(CashAppRouter)
            .pushCallbacks(CashAppRouter)

        val configData = loadLogDropConfig()
        if (configData != null) {
            val (appId, baseUrl) = configData
            if (baseUrl.isNotEmpty()) {
                configBuilder.baseUrl(baseUrl)
            }
            configBuilder.appId(appId)
        }

        LogDrop.init(this, configBuilder.build())

        // Apply the build's Problems mode default (LD_DEMO_PROBLEMS_DEFAULT) at launch.
        DemoControls.init(this)
        DemoImageCache.registerMemoryCallbacks(this)
    }

    private fun loadLogDropConfig(): Pair<String, String>? {
        return try {
            val jsonString = assets.open("logdrop-services.json").bufferedReader().use { it.readText() }
            val jsonObject = JSONObject(jsonString)
            val baseUrl = jsonObject.optString("base_url", "")
            val projects = jsonObject.optJSONObject("projects")
            val project = projects?.optJSONObject(packageName)
            val appId = project?.optString("app_id", "") ?: project?.optString("api_key", "") ?: ""
            if (appId.isNotEmpty()) {
                Pair(appId, baseUrl)
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
