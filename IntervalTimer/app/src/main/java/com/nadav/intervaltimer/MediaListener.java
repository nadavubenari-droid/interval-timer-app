package com.nadav.intervaltimer;

import android.service.notification.NotificationListenerService;

/**
 * Only exists so the user can grant "notification access", which lets the timer
 * see and pause other apps' media sessions (Spotify, YouTube Music...).
 */
public class MediaListener extends NotificationListenerService {
}
