package org.trecho.app.domain

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import android.telecom.TelecomManager

object ProtectedApps {
    private val alwaysProtectedPackages = setOf(
        "com.android.settings",
        "com.android.systemui",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.phone",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.contacts",
        "com.google.android.contacts",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.google.android.apps.maps",
        "net.osmand",
        "net.osmand.plus",
        "app.organicmaps",
        "com.waze"
    )

    private val knownChatPackages = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thoughtcrime.securesms",
        "com.facebook.orca",
        "com.discord",
        "com.viber.voip",
        "jp.naver.line.android",
        "im.vector.app",
        "io.element.android.x"
    )

    private val knownDistractionPackages = setOf(
        // Social & feeds
        "com.instagram.android",
        "com.instagram.lite",
        "com.instagram.barcelona", // Threads
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill", // TikTok alt
        "com.twitter.android",
        "com.reddit.frontpage",
        "ml.docilealligator.infinityforreddit",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android",
        "com.pinterest",
        "com.linkedin.android",
        "com.tumblr",
        "xyz.blueskyweb.app",
        "org.joinmastodon.android",
        "com.keylesspalace.tusky",
        // Video & streaming
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "org.schabi.newpipe",
        "org.polymorphicshade.tubular",
        "tv.twitch.android.app",
        "com.netflix.mediaclient",
        "com.amazon.avod.thirdpartyclient",
        "com.disney.disneyplus",
        "com.wbd.stream",
        // Browsers (commonly used for doomscrolling)
        "com.android.chrome",
        "org.mozilla.firefox",
        "org.mozilla.fennec_fdroid",
        "com.brave.browser",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
        "com.microsoft.emmx",
        "org.cromite.cromite"
    )

    private val demotedUtilityKeywords = listOf(
        "calculator", "calendar", "camera", "deskclock", "clock",
        "documentsui", "files", "nbu.files", "docs", "drive",
        "soundrecorder", "recorder", "keep", "notes", "weather",
        "vending", "fdroid", "stk", "gallery", "photos",
        "gm", "gmail", "mail", "fmradio", "print", "googlequicksearchbox",
        "wellbeing", "fitness", "health", "wallet", "authenticator"
    )

    fun isChatApp(packageName: String): Boolean = packageName in knownChatPackages

    fun classifyAppPriority(
        packageName: String,
        androidCategory: Int
    ): Pair<Boolean, Int> {
        if (packageName in knownDistractionPackages) {
            return true to 0
        }
        val isDistractingCategory = androidCategory == ApplicationInfo.CATEGORY_SOCIAL ||
            androidCategory == ApplicationInfo.CATEGORY_VIDEO ||
            androidCategory == ApplicationInfo.CATEGORY_GAME ||
            androidCategory == ApplicationInfo.CATEGORY_NEWS
        if (isDistractingCategory && packageName !in knownChatPackages) {
            return true to 0
        }

        val lowerPkg = packageName.lowercase()
        val isUtility = androidCategory == ApplicationInfo.CATEGORY_PRODUCTIVITY ||
            demotedUtilityKeywords.any { lowerPkg.contains(it) }
        return if (isUtility) {
            false to 2
        } else {
            false to 1
        }
    }

    fun resolveProtectedPackages(context: Context): Set<String> {
        val pm = context.packageManager
        val protectedSet = mutableSetOf<String>()
        protectedSet.addAll(alwaysProtectedPackages)
        protectedSet.add(context.packageName)

        runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.let { protectedSet.add(it) }
        }

        runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)?.let { protectedSet.add(it) }
        }

        val protectedIntents = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
        )
        for (intent in protectedIntents) {
            runCatching {
                pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                    .mapNotNull { it.activityInfo?.packageName }
                    .forEach { protectedSet.add(it) }
            }
        }

        return protectedSet
    }

    fun loadSelectableUserApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val protectedPackages = resolveProtectedPackages(context)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = pm.queryIntentActivities(launcherIntent, 0)
        val seen = mutableSetOf<String>()
        val results = mutableListOf<InstalledAppInfo>()

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (!seen.add(pkg)) continue
            if (pkg in protectedPackages) continue

            val appInfo = info.activityInfo?.applicationInfo
            val category = appInfo?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
            if (category == ApplicationInfo.CATEGORY_MAPS) continue

            val label = info.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: pkg
            val (isSuggested, bucket) = classifyAppPriority(pkg, category)
            results.add(
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isChatApp = isChatApp(pkg),
                    isSuggested = isSuggested,
                    priorityBucket = bucket
                )
            )
        }

        return results.sortedWith(
            compareBy<InstalledAppInfo> { it.priorityBucket }
                .thenBy { it.label.lowercase() }
        )
    }
}
