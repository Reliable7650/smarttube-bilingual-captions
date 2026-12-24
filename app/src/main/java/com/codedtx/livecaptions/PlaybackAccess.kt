package com.codedtx.livecaptions

import android.service.notification.NotificationListenerService

// MediaSessionManager requires this component. No notification callbacks are used.
class PlaybackAccess : NotificationListenerService()
