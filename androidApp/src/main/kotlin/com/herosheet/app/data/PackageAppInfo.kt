package com.herosheet.app.data

import android.content.Context
import com.herosheet.app.domain.AppInfo
import dev.zacsweers.metro.Inject

@Inject
class PackageAppInfo(
    private val context: Context,
) : AppInfo {
    override val versionName: String
        get() =
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
                .getOrNull()
                .orEmpty()
}
