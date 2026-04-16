package com.lsposed.adblocker.data

import android.graphics.drawable.Drawable
import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Data class representing an installed application
 */
@Parcelize
data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isBlocked: Boolean,
    val versionName: String,
    val versionCode: Long,
    val installTime: Long,
    val updateTime: Long
) : Parcelable {
    
    /**
     * Check if this is a high-priority app for ad blocking
     */
    fun isHighPriority(): Boolean {
        val highPriorityPackages = listOf(
            "com.facebook.katana",           // Facebook
            "com.instagram.android",          // Instagram
            "com.twitter.android",           // Twitter
            "com.tiktok",                   // TikTok
            "com.zhiliaoapp.musically",      // TikTok (old package)
            "com.snapchat.android",          // Snapchat
            "com.google.android.youtube",      // YouTube
            "com.netflix.mediaclient",        // Netflix
            "com.spotify.music",              // Spotify
            "com.discord",                  // Discord
            "com.whatsapp",                 // WhatsApp
            "com.facebook.orca",             // Messenger
            "com.reddit.frontpage",          // Reddit
            "com.pinterest",                // Pinterest
            "com.linkedin.android",          // LinkedIn
            "com.google.android.apps.youtube.music", // YouTube Music
            "com.soundcloud.android",        // SoundCloud
            "com.twitch.android",            // Twitch
            "com.duolingo",                // Duolingo
            "com.candy crush saga",         // Candy Crush
            "com.king.candycrushsaga",     // Candy Crush (official)
            "com.supercell.clashofclans",   // Clash of Clans
            "com.riotgames.league.wildrift", // Wild Rift
            "com.garena.game.kgvp"          // Free Fire
        )
        
        return highPriorityPackages.contains(packageName)
    }
    
    /**
     * Get the app category based on package name patterns
     */
    fun getCategory(): String {
        return when {
            packageName.contains("social") || 
            packageName.contains("facebook") || 
            packageName.contains("instagram") ||
            packageName.contains("twitter") ||
            packageName.contains("snapchat") ||
            packageName.contains("linkedin") ||
            packageName.contains("reddit") -> "Social"
            
            packageName.contains("game") ||
            packageName.contains("clash") ||
            packageName.contains("candy") ||
            packageName.contains("puzzle") ||
            packageName.contains("supercell") -> "Games"
            
            packageName.contains("music") ||
            packageName.contains("spotify") ||
            packageName.contains("soundcloud") ||
            packageName.contains("youtube") -> "Music"
            
            packageName.contains("video") ||
            packageName.contains("netflix") ||
            packageName.contains("twitch") ||
            packageName.contains("tiktok") -> "Video"
            
            packageName.contains("news") ||
            packageName.contains("bbc") ||
            packageName.contains("cnn") -> "News"
            
            else -> "Other"
        }
    }
    
    /**
     * Check if the app is likely to contain ads
     */
    fun hasAds(): Boolean {
        // Free apps are more likely to have ads
        val likelyAdApps = listOf(
            "com.facebook.katana",
            "com.instagram.android", 
            "com.twitter.android",
            "com.tiktok",
            "com.snapchat.android",
            "com.google.android.youtube",
            "com.spotify.music",
            "com.reddit.frontpage",
            "com.pinterest",
            "com.soundcloud.android",
            "com.duolingo",
            "com.king.candycrushsaga",
            "com.supercell.clashofclans"
        )
        
        return likelyAdApps.contains(packageName) || isHighPriority()
    }
}
