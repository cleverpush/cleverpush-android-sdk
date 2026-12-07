# Changelog

## 1.35.38 (07.12.2026)
* Fixed `AppBanner` deep link trigger to support in-app deep links
* Improved subscription Re-sync FCM subscription when channel sender ID changes
* Updated the Firebase Messaging and Play services dependencies so apps using a newer firebase-messaging version, including 25.x, no longer need googleServices { disableVersionCheck = true }. Geofencing still includes play-services-location.

## 1.35.37 (18.11.2026)
* Added the `verification.properties` file required for Google Play SDK Console verification of the `com.cleverpush:cleverpush` SDK.
* Added per-notification presentation options for React Native Android.
* Fixed parent and subtopic checkbox synchronization in the topic dialog.
* Added support for preserving targeting data, including topics, tags, attributes, and Piano segments, when setKeepTargetingDataOnUnsubscribe(true) is enabled.

## 1.35.36 (16.10.2026)
* Fixed consent detection and event queue handling in IabTcfMode.
* Fixed main-thread disk access during SDK initialization.
* Fixed an ANR in HTML banners caused by a layout listener that was not properly unregistered.

## 1.35.35 (23.09.2026)
* Improved subscription sync to trigger immediately when the app version changes.
* Added `isEmpty` attribute targeting to `AppBanner`, allowing app banners to match when an attribute key exists but its value is empty or null.
* Fixed an issue in `AppBanner` where URLs were not loading correctly in the WebView when using the `Open URL in WebView` action.
* Added support for storing the opened deep link URL and passing it as `deeplinkId` when `trackEvent` is called.
* Fixed an issue where `subscribe()` could hang indefinitely on a fresh install when `FirebaseMessaging.getToken()` did not complete. The FCM token request now times out after 60 seconds and `onFailure` is always called when the token request fails.

## 1.35.34 (14.08.2026)
* Prevented `getSubscriptionId` and `CompletionFailureListener` APIs from hanging indefinitely when `autoRegister` is `false` and the user never subscribes.
* Fixed an issue in `trackEvent` when property values are `null`.
* Fixed crashes in `InboxDetailActivity` when the host app uses a `NoActionBar` theme and during handler initialization when opening inbox messages.
* Fixed an image loading error in `InboxView` when no current activity is available.
* Fixed a crash in `PermissionActivity` when it is opened without permission extras.

## 1.35.33 (17.07.2026)
* Added `setGroupNotificationSoundMode(GroupNotificationSoundMode)` to configure notification sounds for grouped notifications, with `FIRST_IN_GROUP_ONLY` and `ALL_NOTIFICATIONS` (default) modes.
* Extended the `notificationId` attribution window for `/subscription/conversion` from 60 minutes to 24 hours.
* Fixed an issue where event-triggered `AppBanner`s were not displayed when events were tracked after opening a push notification.
* Added platform-specific font support for `AppBanners`.

## 1.35.32 (02.07.2026)
* Added support for bypassing targeting conditions for `AppBanner` attached to push notifications when sent via AppBanner → Test Push.
* Added BLE/iBeacon monitoring with automatic event tracking, along with `initBeacons()` and `initBeacons(Activity)` methods for beacon setup and monitoring.
* Added an optional `onBeaconDetected(listener)` callback method for matched beacons.
* Added `setBeaconEventInterval(minutes)` to control beacon re-trigger frequency within an app session.
* Added `setBeaconDebugScanAll(boolean)` for diagnostic unfiltered scanning and verbose logging.

## 1.35.31 (25.06.2026)
* Added a Proguard rule for `NotificationServiceExtension`.
* Added support for RelativeToDelivery expiration for `AppBanner`, along with `clearAllBannerDeliveryDates()` and `clearBannerDeliveryDate(bannerId)` methods to clear stored delivery data.
* Added configurable button borders for AppBanner, including border width, color, and styles (solid, dashed, dotted).

## 1.35.30 (11.06.2026)
* Added new methods `unmarkSubscriptionAsTest` and `unmarkSubscriptionAsTest(CompletionFailureListener)` to unmark a subscription as test.
* Added a new Attribute condition type in Targeting for AppBanner: Exists/NotExists
* Fix app banners not appearing when a banner-carrying push is tapped from the background
* Fixed an issue in `AppBanner` where, when non-blocking mode was enabled, a gray background was shown instead of the configured background color.

## 1.35.29 (01.06.2026)
* Added a `Select All` / `Remove All` option for topic selections in `TopicDialog`
* Added `setPianoSegments` method to sync Piano segments to a subscription

## 1.35.28 (21.05.2026)
* Improved FCM token sync reliability and stale token recovery
* Added support for topic name translations in `TopicDialog`
* Added support for non-blocking in-app banners via `setAppBannersNonBlocking(true)` to allow background interaction while banners are visible
* Updated Firebase Messaging dependency range to support v25.x versions
* Added support for FCM push token regeneration by detecting regeneratePushTokenRequestedAt changes

## 1.35.27 (17.04.2026)
* Fix FCM token retrieval for latest Firebase and add safe fallback handling

## 1.35.26 (16.04.2026)
* Optimized `AppBanner` button background colors by supporting 3- and 8-digit hex values (expands #RGB → #RRGGBB and converts #RRGGBBAA → #AARRGGBB)
* Fixed a cold-start race condition that cleared CleverPush during notification taps, causing deep links to fail after app restart.
* Fixed an issue in `setSubscriptionAttribute` where the subscription attribute queue could get stuck on API failures by ensuring it advances in the failure path
* Added validation to ensure APIs are only executed when a valid `channelId` is available.
* Added new methods `markSubscriptionAsTest` and `markSubscriptionAsTest(CompletionFailureListener)` to mark a subscription as test.

## 1.35.25 (11.03.2026)
* Added a JS bridge to send subscription context (subscriptionId, channelId) to HTML AppBanner.
* Fixed an issue in `AppBanner` carousel swipe, where swiping back goes to the next screen instead of triggering the previous screen.
* Added a new method `removeSubscriptionAttribute(attributeId)`, `removeSubscriptionAttribute(attributeId, CompletionFailureListener)` and `removeSubscriptionAttributes(attributeIds)` to clear single or multiple attributes from subscriptionId.

## 1.35.24 (skipped)
* Version skipped. See 1.35.25 for the actual release.

## 1.35.23 (02.02.2026)
* Added a new method `removeAllNotifications` to clear all locally stored notifications.

## 1.35.22 (20.01.2026)
* Fixed an issue in `removeNotification` where the associated group summary notification was not being cleared from the Android notification center.

## 1.35.21 (22.12.2025)
* Fixed a crash that occurred while rendering `HTML AppBanner`.

## 1.35.20 (18.12.2025)
* Optimized the `AppBanner` flow to prevent banners from getting stuck in a “showing” state when rendering fails, by improving activity/window lifecycle checks and validating image URLs.
* Fixed an issue where the `CleverPush` instance and session listener were being removed while the app was still running.

## 1.35.19 (16.12.2025)
* Fixed an issue in `AppBanner` which caused too big spacing in after text blocks.

## 1.35.18 (03.12.2025)
* Fixed an issue in `AppBanner` where the ConnectedBanners functionality was not working and all banners were displayed.
* Fixed an issue in `AppBanner` where calling a trigger event without a property, while the trigger was configured with a property, caused a null pointer exception.  

## 1.35.17 (26.11.2025)
* Fixed an issue in `AppBanner` where scroll-down functionality was not working when the banner position was set to top, bottom, or center. 
* Fixed a bug in `HTML AppBanner` where event tracking did not work when the HTML content did not include a `<body>` tag.

## 1.35.16 (18.11.2025)
* Implemented rich-text formatting support in `AppBanner` text fields, including bold, italic, underline, and strikethrough.
* Added an option to fetch received notifications from the API via getNotifications(combineWithApi, NotificationsCallbackListener).

## 1.35.15 (16.10.2025)
* Fixed an issue in the topic dialog where topics were not preselected during the opt-in process. 
* Added functionality to `AppBanner's EveryXDays Frequency` to display the banner the first time it’s created, and then reappear only after X days.

## 1.35.14 (07.10.2025)
* Fixed an issue with `Disable/Enable AppBanner` where the banner was not displaying after calling `enableAppBanners()`

## 1.35.13 (26.09.2025)
* Resolved an issue where the `AppBanner` trigger was not being checked when received through push.

## 1.35.12 (23.09.2025)
* Resolved an issue with the `AppBanner` trigger: durations greater than x seconds are now handled correctly.
* Optimized session increment handling: a session is now increments once per app open.

## 1.35.11 (16.09.2025)
* Enhanced the App-Banner JS method `handleLinkBySystem` to support multiple link types, including `mailto:`, `tel:`, `market/Play Store`, and standard `http/https` links.

## 1.35.10 (12.09.2025)
* Notifications are now grouped by their respective channels instead of being grouped all together.
* Added new JS method `handleLinkBySystem` for HTML `AppBanners` that allows composing emails directly using the native Mail app. In an HTML banner, you can now use: `CleverPush.handleLinkBySystem('mailto:example@email.com');`
* Added runtime setters to StoryView to configure stories without requiring XML

## 1.35.9 (03.09.2025)
* Fixed a bug in notifications where the color was not being applied correctly. The color is now applied to both individual and summary notifications.

## 1.35.8 (19.08.2025)
* Added feature to sync channel topics with notification categories, automatically subscribing or unsubscribing from topics based on the notification channel status.
* Added support for syncing subscription tags from the backend to local.

## 1.35.7 (08.08.2025)
* Optimized the handling of notifications marked as read or unread using `setRead()`

## 1.35.6 (08.08.2025)
* Added support for persisting `setRead(true)` updates in local storage. Notifications marked as read or unread using `setRead()` are now correctly reflected in the `InboxView`.

## 1.35.5 (29.07.2025)
* Implemented a new method, `trackInboxClicked`, in Notification class to enable tracking of notification clicks.

## 1.35.4 (29.07.2025)
* Fixed an issue where notifications opened from the `InboxView` were not being marked as read.
* Added API call to track notification clicks in the `InboxView`.
* Added Android OS version targeting support for `AppBanner`.

## 1.35.3 (08.07.2025)
* Fixed an issue where notifications were not grouped correctly

## 1.35.2 (02.07.2025)
* Added a new Attribute condition type in Targeting for `AppBanner`: Contains Substring

## 1.35.1 (29.06.2025)
* Fixed a bug in `AppBanner` where trigger `DaysSinceInitialization` was not working correctly

## 1.35.0 (19.06.2025)
* Implemented In-App-Banner Attribute OR-Logic for Targeting
* Implemented In-App-Banner Display Limit per Day and/or Session

## 1.34.43 (06.06.2025)
* Fixed an issue in `setMaximumNotificationCount` where the value was ignored when the app was killed. 
* Fixed a bug in `AppBanner` where images were not loading correctly in the WebView when using `Open URL in WebView` action.

## 1.34.42 (30.05.2025)
* Fixed a bug in `AppBanner`, where the banner targeting with attribute-not contain is not working properly

## 1.34.41 (23.05.2025)
* Fixed a bug in `AppBanner`, where the banner targeting with language not working properly

## 1.34.40 (12.05.2025)
* Added optional `removeFromNotificationCenter` parameter to `removeNotification()` to also remove notifications from the system notification center.

## 1.34.39 (07.05.2025)
* Optimise `showTopicsDialogue` functionality with subscription flow.
* Implemented caching for notification icons with a limit to prevent missing icons in grouped notifications.
* Fixed badge count issue on Android where `setIncrementBadge(true)` always showed 1 when app was killed.

## 1.34.38 (22.04.2025)
* Fixed a bug where notification sounds would still play even when the device was on silent or vibrate mode.

## 1.34.37 (17.04.2025)
* Fixed a bug where notification sounds would still play even when the device was on silent or vibrate mode.

## 1.34.36 (16.04.2025)
* Created a new method `showAppBanner` with `AppBannerClosedListener`.
* Optimized `NotificationReceivedCallbackListener`. 

## 1.34.35 (11.04.2025)
* App Banners: Make sure Channel ID is always available, even when app banners are shown before the SDK was fully initialized.

## 1.34.34 (10.04.2025)
* App Banners: Make sure Channel ID is always available, even when app banners are shown before the SDK was fully initialized.

## 1.34.33 (10.04.2025)
* Implemented `setAppBannerClosedListener` for `showAppBanner`

## 1.34.32 (06.04.2025)
* Fixed a bug in the `HTML AppBanner` where the banner was not resizing when rotating the device.
* Added a feature to open the latest notification when clicking on a group of notifications.

## 1.34.31 (28.03.2025)
* Migrated deprecated edge-to-edge display APIs for Android 15
* Fixed bug in `AppBanner`, where event trigger not working correctly. 
* Changed the default SDK endpoint to a new subdomain for API requests.

## 1.34.30 (12.03.2025)
* Further improvements for App Banners in landscape mode on tablets

## 1.34.29 (10.03.2025)
* Further improvements for App Banners in landscape mode on tablets

## 1.34.28 (06.03.2025)
* Further improvements for App Banners in landscape mode on tablets

## 1.34.27 (06.03.2025)
* Fixed an edge case with App Banners in landscape mode on tablets (image too large)

## 1.34.26 (05.03.2025)
* Fixed an edge case with App Banners in landscape mode on tablets (image too large)

## 1.34.25 (05.03.2025)
* Added a feature to open the App Settings in `ChatView`. If notification permission was previously denied, clicking the `Enable Chat Now` button will redirect users to the `App Settings`.
* Fixed a bug in `push notifications` where a custom notification sound can now be set through the `notification category`.
* Implemented a meta-data entry to set the default notification icon: `<meta-data android:name="com.cleverpush.default_notification_icon" android:resource="@drawable/push_icon" /> `
* Implemented a meta-data entry to set a custom notification color: `<meta-data android:name="com.cleverpush.default_notification_color" android:resource="@color/teal" /> `

## 1.34.24 (26.02.2025)
* Resolved a bug in `AppBanner` where the banner would close if clicked anywhere outside of it. 
* Fixed a potential crash when receiving a push notification with AppBanner.

## 1.34.23 (17.02.2025)
* Added a feature to retrieve updated subscribed topics from the dashboard.
* Resolved a bug in `InboxView` where setting a custom font family caused an error and prevented the inbox view list from displaying.

## 1.34.22 (10.02.2025)
* Resolved a bug in `AppBanner for Push Notification` where the banner sometimes displayed multiple times.

## 1.34.21 (29.01.2025)
* Resolved a crash issue in `AppBanner` when targeting an attribute whose value is an array type while performing `pushSubscriptionAttributeValue` or `setSubscriptionAttribute`.

## 1.34.20 (22.01.2025)
* `setSubscriptionAttribute`, `addSubscriptionTag/Tags`, and `removeSubscriptionTag/Tags` are now synchronized to ensure thread-safe operations and consistent updates.
* Added the `setSubscriptionAttributes` method to allow setting multiple key-value pairs in a single request for improved efficiency.

## 1.34.19 (07.01.2025)
* Fixed an issue in `AppBanner` where banners with images were laggy when displayed.
* Ensured that the `Open URL` action in `AppBanner` is always executed as the last action.
* Added a feature to display `AppBanner` while the app is in the foreground upon receiving a `silent push notification`.

## 1.34.18 (17.12.2024)
* Added support for Firebase Messing Version 24.
* Optimized `notificationOpenedCallback` for notifications by adding the `setCustomNotificationActivityEnabled` method, allowing to launch a custom activity through `notificationOpenedCallback` by setting `setCustomNotificationActivityEnabled(true)`

## 1.34.17 (28.11.2024)
* Optimized trackStoryOpened for `StoryView` statistics

## 1.34.16 (22.11.2024)
* Added `copyToClipboard` method to HTML app banners

## 1.34.15 (22.11.2024)
* Optimized trackStoryShown for `StoryView` statistics
* Added support for `getSubscriptionAttribute` in `AppBanner's HTML block`.

## 1.34.14 (19.11.2024)
* Optimized the loading animation in `StoryView`, with the border visibility set to gone.
* Added a new trigger for `AppBanner`: Days since installation.
* Added a feature in `AppBanner` to set the frequency for displaying the banner every X days.

## 1.34.13 (14.11.2024)
* Optimized loading animation for `StoryView`(border_color_loading, border_color_loading_dark_mode).

## 1.34.12 (31.10.2024)
* Made the `context` getter public for `NotificationReceivedEvent` in `NotificationServiceExtension`.
* Added more customization option in `StoryView`. (title_max_text_size, title_min_text_size, sub_story_unread_count_badge_height, sub_story_unread_count_badge_width)

## 1.34.11 (21.10.2024)
* Optimized `StoryView` for unreadCount.

## 1.34.10 (14.10.2024)
* Optimized `StoryView` statistic tracking.

## 1.34.9 (08.10.2024)
* Optimised dark mode support for `StoryView` using `setDarkModeEnabled(boolean)`, which now applies dark or light mode based on system settings.
* Fixed an issue in `AppBanner` where the app version filter with "between" targeting was not working.
* Fixed an issue in `AppBanner` where background color was not set correctly if there was a trailing space.

## 1.34.8 (05.10.2024)
* Optimised the `StoryView` to support automated resuming of stories after opening a URL inside a story

## 1.34.7 (04.10.2024)
* Optimised the `StoryView` and added more customization options support dark mode UI.(border_color_dark_mode, background_color_dark_mode, text_color_dark_mode, sub_story_unread_count_background_color_dark_mode, sub_story_unread_count_text_color_dark_mode)

## 1.34.6 (26.09.2024)
* Track confirm-alert statistics also on denied notification permissions.

## 1.34.5 (24.09.2024)
* Optimised the `StoryView`, and Added support for grouping stories.

## 1.34.4 (17.09.2024)
* Optimized `StoryView` by removing the margin when `unread_count_visibility` is not set to `visible`.
* Fixed an issue in `StoryView` where stories couldn't be opened when implementing `setOpenedListener`.

## 1.34.3 (13.09.2024)
* Optimised the `StoryView` and added more customization options (restrict_to_items, story_icon_height_percentage)
* Added a feature in `AppBanner's` HTML block to support for navigating to the next or previous screen, as well as jumping to a specific screen.

## 1.34.2 (04.09.2024)
* Added a feature in the `StoryView` and implemented the `track-opened` and `track-shown` APIs for the story widget.
* Fixed an issue in `SetTrackingConsent` where, when setting `SetTrackingConsent(false)`, attributes and tags were not being removed.

## 1.34.1 (29.08.2024)
* Added a feature in `AppBanner` to support `trackEvent` in actions on buttons and images.

## 1.34.0 (20.08.2024)
* Added more customization option in `StoryView`. (border_margin, border_width, close_button_position, title_position, restrict_to_three_items, sub_story_unread_count_visibility, sub_story_unread_count_background_color, sub_story_unread_count_text_color, sort_to_last_index)

## 1.33.28 (09.08.2024)
* Fixed the issue whereby `removeSubscriptionTopic` and `addSubscriptionTopic` were not functioning correctly when the internet was unavailable.
* Resolves issue in `getNotifications`, notification not updated correctly. 

## 1.33.27 (25.07.2024)
* Fixed an issue in `TopiDialog`, In dark mode text was not showing in `MaterialComponents.Light` theme

## 1.33.26 (23.07.2024)
* Optimised the `setConfirmAlertShown` function.

## 1.33.25 (12.07.2024)
* Migrate default shared preferences to CleverPush shared preferences
* Added feature in `AppBanner`, Trigger: Has Push Permission via System
* Added ACCESS_BACKGROUND_LOCATION permission for GeoFence

## 1.33.24 (25.06.2024)
* Fixed an issue in `AppBanner` where the banner image is not displaying according to scale when banner position is center, top or bottom.

## 1.33.23 (20.06.2024)
* Fixed an issue in `AppBanner` where the banner would not close when an URL was opened in the web view.

## 1.33.22 (17.06.2024)
* Added more customization option in `StoryView`. (story_icon_corner_radius, story_icon_space, story_icon_shadow, border_visibility)
* Added feature in `AppBanner` to support event property filters in targeting section.

## 1.33.21 (03.06.2024)
* Resolved an issue in `HTML AppBanner`. It was not scrollable.
* Optimize the `InitializeListener` for `init`(Added `onInitializationSuccess` and `onInitializationFailure` methods).

## 1.33.20 (29.05.2024)
* For NON-HTML `AppBanner` the Content needs to be centred vertically.
* Optimised close button in `WebView` for `AppBanner`.

## 1.33.19 (03.05.2024)
* Resolved the issue of `ConcurrentModificationException` in `setTrackingConsent`
* Optimised conversion tracking. Pass `lastClickedNotificationId` in `trackEvent` if it was within 60 minutes of the trackEvent call.

## 1.33.18 (22.04.2024)
* Resolved the issue of `ConcurrentModificationException` in `setTrackingConsent`

## 1.33.17 (19.04.2024)
* Optimised `setsubscriptionchanged` function for `ChatView`
* Optimize close button position for HTML Banner.

## 1.33.16 (10.04.2024)
* Added a feature in `AppBanner` to support geo fence in actions on buttons and images.

## 1.33.15 (03.04.2024)
* Resolved the issue of trackSessionStart. Now, trackSessionStart is called whenever a user subscribes.
* Added a feature in `AppBanner` to support multiple actions on buttons and images.

## 1.33.14 (29.03.2024)
* Resolved the issue of trackSessionStart. Now, trackSessionStart is called whenever a user subscribes.
* Implemented `setBadgeCount` and `getBadgeCount` methods for managing the notification badge count.
* Added a feature in `AppBanner` for the Deeplink Trigger condition.

## 1.33.13 (26.03.2024)
*  Fixed a potential crash in push notification for deeplink

## 1.33.12 (22.03.2024)
*  Fixed a potential crash in HMS and FCM after getting a push notification for Android version less than 26.

## 1.33.11 (14.03.2024)
* Optimized TCF2 API, do not replay queued events after consent is given

## 1.33.10 (13.03.2024)
* Optimized removing of tags and attributes after revoking tracking consent
* Optimized TCF2 API, do not replay queued events after consent is given

## 1.33.9 (12.03.2024)
* Fixed a bug in TCF, When update the consent update the status immediate.
* Fixed a bug in update badge count.
* Fixed a potential crash when push URL is null in deeplink.

## 1.33.8 (28.02.2024)
* For displaying notifications, use `NotificationServiceExtension` instead of `NotificationExtenderService`, which is now deprecated. Refer to the documentation for more information: https://developers.cleverpush.com/docs/sdks/android/extension

## 1.33.7 (28.02.2024)
* Optimised the showBanner method for always saving banner IDs in preferences.
* Fixed race condition in `getChannelConfig`
* Resolved the issue of the wrong screen ID passing in the app banner.
* Added feature to display silent push app banner.

## 1.33.6 (14.02.2024)
* Optimize TCF code when revoke the consent.

## 1.33.5 (02.02.2024)
* Fixed a bug for TCF.

## 1.33.4 (01.02.2024)
* Optimize customer listener(Added log for the specific error.)
* Fixed a bug in notification action button.

## 1.33.3 (16.01.2024)
* Added feature in `InboxView` to support GIF image.
* Fixed a bug in `AppBanner`, remove space between text and image.

## 1.33.2 (05.01.2024)
* Added feature in `AppBanner` to support GIF image.
* Added feature to display Action Buttons in notification.

## 1.33.1 (06.12.2023)
* Fixed a bug in `AppBanner`, remove space between text and image.

## 1.33.0 (05.12.2023)
* Support app banner targeting from previously tracked events
* Stop follow-up campaigns on revoked tracking consents

## 1.32.4 (01.12.2023)
* Automatically remove targeting data (tags, attributes) when tracking consent has been revoked

## 1.32.3 (28.11.2023)
* Added new method `setSubscriptionAttribute` to support multiple attribute value as array

## 1.32.2 (27.11.2023)
* Added feature to disable notification permission dialog `setAutoRequestNotificationPermission`
* Added feature to auto resubscribe `setAutoResubscribe`

## 1.32.1 (26.11.2023)
* Fixed version in gradle.properties

## 1.32.0 (26.11.2023)
* IAB TCF compatibility added
* Support `every time on trigger` app banner trigger type

## 1.31.19
* Fixed a potential crash when subscribe or notification object is null in HMS push `onMessageReceived`
* Optimized HTTP calls with retry functionality

## 1.31.18
* Fixed `pullSubscriptionAttributeValue` behaviour
* Optimized app banner voucher codes

## 1.31.17
* Fixed a bug in `AppBanner`, add JavaScriptInterface in HTML block
* Fixed a bug in `AppBanner`, background color not applying when enable multiple screen 

## 1.31.16
* Fixed a bug in `AppBanner`, image scale is not being applied.
* Improved analytics for `AppBanner`: track unique-total click and unique-total delivered

## 1.31.15
* Fixed a potential crash when `createdAt` is null in Notification

## 1.31.14
* Fixed a potential crash when `currentActivity` is null in GeoFences

## 1.31.13
* Optimized `setAuthorizerToken` method for GET request
* Add provision for the .otf font family and button's text font family in `AppBanner`

## 1.31.12
* Fixed a bug in `ChatView`, removed setWebContentsDebuggingEnabled

## 1.31.11
* Fixed a bug in `AppBanner`, JavaScript is not working in WebView 
* Fixed a race condition for `AppBanner` not displaying from notification 

## 1.31.10
* Fixed a bug with `StoryView` which could result in crashes
* Fixed race condition in `init` for `subscribe` and `AppBanner`
* Fixed a bug for `setSubscriptionAttribute`

## 1.31.9
* Fixed a bug with AppBanner AppVersion Targeting

## 1.31.8
* Added feature of auto handle deep link for notification
* Code optimization for ANR

## 1.31.7
* Fixed bug for `trackEvent`

## 1.31.6
* Implemented `setAppBannerShownListener`

## 1.31.5
* Added support for `InitializeListener` in `init()` method

## 1.31.4
* Optimized ChatView behaviour when Channel ID changes

## 1.31.3
* Optimized `subscribe` method for ChatView

## 1.31.2
* Fixed logic for displaying text alignment in app banner
* Fixed bug for inbox view detail screen 

## 1.31.1
* Added feature for displaying voucher code in app banner comes from notification
* Fixed bug for displaying topic dialog
* Added feature to set an authorization token that will be used in an API call.

## 1.31.0
* Added feature for app banner unsubscribe trigger
* Fixed logic for displaying app banners image block
* Fixed bug for material TabLayout in app banner

## 1.30.15
* Increased supported Google Play Services Location Version to 21.0.X

## 1.30.14
* Added support for preview ChatView (unsubscribed)

## 1.30.13
* Added loading spinner
* Fixed a bug in `AppBanner`, displayed duplicate elements in banner

## 1.30.12
* Added feature to set the app banner close button position 
* Added feature for chat view theme color customization

## 1.30.11
* Fixed logic in topics dialog when feature "show topics dialog again on changed topics" is enabled

## 1.30.10
* Fixed a bug with logging which could result in crashes

## 1.30.9
* Fixed Topics Dialog theme
* Support custom fonts for app banners in `res/**` folders

## 1.30.8
* Added callback to SetSubscriptionAttributeResponseHandler

## 1.30.7
* Added StoryViewOpenedListener

## 1.30.6
* App Banners: disabled animations for images while loading
* App Banners: filter banners for timing + targeting before returning in `getAppBannersByGroup`
* App Banners: timing fixed for Android 6
* App Banners: support for notch background color

## 1.30.5
* App Banners: Support "Copy to clipboard" action

## 1.30.4
* Optimized storyview performance and fixed a bug

## 1.30.3
* Fixed sorting and parallel showing of multiple app banners

## 1.30.2
* Fixed HTML AppBanner background color transparent by default

## 1.30.1
* Added more customization options and `setWidgetId` function for `StoryView`

## 1.30.0
* Implemented inbox view detail screen
* Fixed topics dialog style

## 1.29.5
* Fixed notification tracking for conversion events

## 1.29.4
* Added `getTitle`, `getDescription` and `getMediaUrl` to banners
* Optimized `StoryView` activity logic

## 1.29.3
* Further Optimized HTML AppBanner support (added more JS bridge methods)

## 1.29.2
* Fixed a bug connected to removeSubscriptionTopic
* Optimized HTML AppBanner support
* Fixed base64 encoding for AppBanner webview

## 1.29.1
* Fixed logic for app banner conditions when using properties

## 1.29.0
* Removed `triggerAppBannerEvent` method. App banners can now be triggered with the `trackEvent` method.

## 1.28.1
* Added optional failure callbacks for `addSubscriptionTag`, `removeSubscriptionTag`, `addSubscriptionTopic` and `removeSubscriptionTopic`

## 1.28.0
* Support app banner dark mode settings + connected banners (see app banner settings in CleverPush for more information)

## 1.27.7
* Prevent crash in `PermissionActivity` when callback is null

## 1.27.6
* Fixed missing activity in case onActivityResumed is not called

## 1.27.5
* Added try catch for possible race condition

## 1.27.4
* Fixed missing `fcmId` in request to CleverPush API.

## 1.27.3
* Fixed crash when runnable throws an exception

## 1.27.2
* Release new `NotificationOpenedCallbackListener` (see documentation)

## 1.27.1
* Added `getDeviceToken` method

## 1.27.0
* Make `areNotificationsEnabled` method public

## 1.26.9
* Improve permission activity styling

## 1.26.8
* Added ability to specify custom `dialogActivity` in `subscribe` method
* Improved app banner targeting behaviour

## 1.26.7
* Fixed app banner attribute targeting
* Added new method to support showing app banner drafts: `setAppBanerDraftsEnabled`

## 1.26.6
* Fixed race condition in `showTopicsDialog` method

## 1.26.5
* Support app banner language filters
* Implement methods to optionally disable app banner statistic tracking

## 1.26.4
* Updated proguard to prevent gson issue

## 1.26.3
* Implemented optional callback for `unsubscribe` method

## 1.26.2
* Publish maven package with `api` scope for dependencies to potentially fix errors where proguard rules from dependencies were not included

## 1.26.1
* Added more logs and try-catch to prevent potential crash

## 1.26.0
* Implemented optional Device ID feature to prevent duplicate notifications on multiple apps of the same package name group.

## 1.25.2
* Fixed potential crashes in AppBanners

## 1.25.1
* Support disabling of badge counts via Notification Categories

## 1.25.0
* Android 13 support

## 1.24.2
* Improved app banner version filter conditions

## 1.24.1
* Added ability to set own log listener via `setLogListener`

## 1.24.0
* Added support for attribute filter relations
* Implemented setMaximumNotificationCount method
* Implemented add/removeSubscriptionTopic methods

## 1.23.6
* Optimized app banner trigger conditions

## 1.23.5
* Implemented `setKeepTargetingDataOnUnsubscribe` method

## 1.23.4
* Optimized layout for app banners with multiple buttons

## 1.23.3
* Implemented `setCustomActivity` method

## 1.23.2
* Optimized ActivityLifecycleListener behaviour

## 1.23.1
* Implemented `SubscribeCallbackListener` which can be passed as an argument to the `subscribe` method

## 1.23.0
* Disable `subscribe` calls when notification permission has been disabled.
* Added version filters for app banners
* Added multiple screen support for app banners without carousel

## 1.22.1
* Implemented `isAppOpen` method used by Cordova SDK

## 1.22.0
* Implemented `triggerFollowUpEvent` method

## 1.21.2
* Implemented FCM `onNewToken` listener

## 1.21.1
* Fixed topics dialog scrolling

## 1.21.0
* Optimized Activity resume behaviour when notifications are opened
* Implemented meta data entry for disabling default activity launching: `<meta-data android:name="com.cleverpush.notification_open_activity_disabled" android:value="false" />`

## 1.20.2
* Fixed topics dialog behaviour on cancel

## 1.20.1
* Implemented `setIgnoreDisabledNotificationPermission` to subscribe users, even when the notification permission has not been accepted (disabled by default).

## 1.20.0
* Optimized topics dialog behaviour
* Fixed a race condition when adding tag directly after subscribing

## 1.19.9
* Keep image aspect ratio in TEXT_WITH_IMAGE notification style

## 1.19.8
* Make sure tags are added and removed one after another to prevent race conditions

## 1.19.7
* Optimized Notification category setup

## 1.19.6
* Added condition in ActivityLifecycleListener to prevent NPE in Android 7

## 1.19.5
* Optimized edge case in parseColor utility method

## 1.19.4
* Reverted SerializedName change in Notification class

## 1.19.3
* Further optimized cursor pagination for `getNotificationsCombined`

## 1.19.2
* Optimized cursor pagination for `getNotificationsCombined`

## 1.19.1
* Added pagination cursor for `getNotifications` call

## 1.19.0
* Updated several dependencies (AndroidX, maximum FCM & Google play services versions)
* Added more try-catch handlers to prevent crashes in edge cases

## 1.18.15
* Added safety check in ActivityLifecycleListener to prevent NPE

## 1.18.14
* Added `getAppBanners` method

## 1.18.13
* Added App Banner targeting filter: subscribed state

## 1.18.12
* Added `removeNotification(id)` method

## 1.18.11
* Optimized `createdAt` field for `Notification` class

## 1.18.10
* Do not use Topics Dialog title from config if it's empty
* Optimized displaying of app banners - wait until root view is ready

## 1.18.9
* Added ability to disable nightmode adaption via `disableNightModeAdaption()` (e.g. for topics dialog checkboxes)

## 1.18.8
* Further optimized getInstance calls to CleverPush main class from AppBannerModule

## 1.18.7
* Optimized getInstance calls to CleverPush main class from AppBannerModule

## 1.18.6
* Fixed Release

## 1.18.5
* Optimized setUpNotificationCategoryGroups function to prevent exception

## 1.18.4
* Fixed another NullPointerException in App Banners when Activity is null

## 1.18.3
* Automatically set up notification categories on init
* Fixed NullPointerException in App Banners when Activity is null

## 1.18.2
* Fixed NullPointerException when opening App Banner URL in WebView

## 1.18.1
* Added ability to set listeners outside of `init` methods

## 1.18.0
* Automatically re-sync when device token changes (might happen during development)
* Add ability to specify custom Notification Styles

## 1.17.0
* Updates for Android 12

## 1.16.5
* Delayed CleanUpService start until first Activity is ready
* Added new getNotifications(true, callback) method which can combine notifications from local storage and from the API

## 1.16.4
* Fixed ActivityLifecycleListener removing CleverPush instance too early

## 1.16.3
* Improved 'autoRegister: true' behaviour when user has unsubscribed.

## 1.16.2
* Fixed NotificationOpenedHandler firing twice when re-opening app from background
* Addressed possible memory leaks

## 1.16.1
* Optimized app review feedback email

## 1.16.0
* Added App Stories
* Added methods for adding / removing multiple tags at once

## 1.15.6
* Improved Topics Dialog behaviour

## 1.15.5
* App Banners: Optimized app banner behaviour

## 1.15.4
* Optimized behaviour for downloading Notification images

## 1.15.3
* Added ProGuard consumer rules

## 1.15.2
* App Banners: prevent showing multiple banners at the same time
* App Banners: Validate "stopAt" field for banners triggered manually or by notification

## 1.15.1
* Catch FCM exceptions in onReceivedMessage listener to prevent crash on invalid payloads

## 1.15.0
* Added `pushSubscriptionAttribute`, `pullSubscriptionAttribute` and `hasSubscriptionAttributeValue` methods for array attributes
* Result from getSubscriptionAttributes added to Map<String, Object>

## 1.14.5
* Improved style of topics dialog

## 1.14.4
* Improved Behaviour of App Banners
* Improved internal storage of received notifications

## 1.14.3
* Improved Behaviour of App Banners

## 1.14.2
* Optimized Topics Dialog for Dark Mode

## 1.14.1
* Optimized Topics Dialog behaviour when shown multiple times

## 1.14.0
* Improved App Banner Positions (Top, Center, Bottom)
* Added Support for Firebase SDK 22+
* Improved "Uncheck all topics" behaviour
* Added methods for enabling an disabling App Banners

## 1.13.1
* Improved App Banner Layout for tablets

## 1.13.0
* Improved App Banner Conditions
* New App Banner block type: HTML
* Support custom fonts in App Banner
* Open App Banner via Notification

## 1.12.1
* Improved behaviour of automatic incrementing of badge count

## 1.12.0
* Introduced optional 'Deselect all' checkbox in TopicsDialog (can be enabled in your CleverPush topic settings).
* Support app banners with HTML content

## 1.11.1
* Optimized silent notifications

## 1.11.0
* Added support for silent push notifications

## 1.10.0
* Provide new methods for tracking deliveries and clicks when using the `NotificationExtenderService` with own Notifications
* Updated to latest Firebase dependencies

## 1.9.1
* Resolved a race condition where the NotificationOpenedHandler might yield the wrong notification for multiple notification received at the exact same time.

## 1.9.0
* Added extra null check for subscription_id (#4)

## 1.8.12
* Allow notifications with empty titles

## 1.8.11
* Custom Data support for Topics

## 1.8.10
* Fixed translation

## 1.8.9
* Fixed Notification colors

## 1.8.8
* Added ability to specify a Theme ID (`R.style.Theme_…`) for the Topics Dialog

## 1.8.7
* Use AlertDialog from AndroidX

## 1.8.6
* Fixed Exception in NotificationCategory class

## 1.8.5
* Added platform name to App Banner path to make filtering by platform possible in the backend.

## 1.8.4
* Add try-catch black inside NotificationExtenderService

## 1.8.3
* Clear subscription data incl. Topics, Tags and Attributes when changing Channel ID

## 1.8.2
* Allow automatic automatic replacing of active Notifications in status bar when the same Tag / ID is used.

## 1.8.1
* Fixes for App Banner Images

## 1.8.0
* New App Banners

## 1.7.5
* Added `externalId` to ChannelTopics

## 1.7.4
* Reset Channel Config when Channel ID changes in `init`

## 1.7.3
* Added `enableDevelopmentMode` to bypass config cache
* Automatically re-subscribe when Channel ID changes

## 1.7.2
* Fixed sorting of getAvailableTopics result

## 1.7.1
* Fixed empty FCM ID when calling subscribe before init has finished

## 1.7.0
* New Badge Support

## 1.6.7
* Fixed JSONException inside `getAvailableTopicsFromConfig`

## 1.6.6
* Handle empty FCM notification data

## 1.6.5
* Update ChannelTopic object

## 1.6.4
* Added various Notification Category features

## 1.6.3
* Fixed ExtenderService with Carousel Notifications

## 1.6.2
* Support child topics

## 1.6.1
* Modified `setTrackingConsent` behaviour: If called with `false` no more future tracking calls will be queued and all recent queued calls will be removed

## 1.6.0
* Added `TrackingConsentListener`

## 1.5.0
* Support custom `NotificationExtenderService` (see docs)

## 1.4.1
* Fix for Notification Channel sounds

## 1.4.0
* Custom sound support

## 1.3.0
* Easier tagging support

## 1.2.0
* Support for Android Notification Channels

## 1.1.0
* Support for HMS (Huawei Mobile Services)

## 1.0.0
* Breaking Change: Migrated to AndroidX
* Breaking Change: Set minSdkVersion to 16
* Updated Gradle Plugin to 3.5.3
* Updated Google Services Plugin to 4.3.3
* Updated Gson to 2.8.6
* Deprecated CleverPushInstanceIDListenerService
* Compatible with newest Firebase libraries

## 0.6.0
* Updated google services + gradle

## 0.5.9
* Added `init` method only with channel ID parameter

## 0.5.8
* Improved App Review dialog

## 0.5.7
* Add ability to delay topics dialog by opens / days / seconds

## 0.5.6
* Minor fix

## 0.5.5
* Transmit last received notification

## 0.5.4
* Event Tracking fix

## 0.5.3
* Added createdAt property for Notifications

## 0.5.2
* Crash Fixes in Fcm Listener

## 0.5.1
* Geo Fence Fixes

## 0.5.0
* Added Geo Fences

## 0.4.3
* Added `TopicsDialogListener`

## 0.4.2
* Sync subscribed topics from API to Client

## 0.4.1
* Added `NotificationReceivedCallbackListener` with ability to set if notification should be shown

## 0.4.0
* Added `trackEvent`
* Added Carousel Notifications

## 0.3.3
* Added `getAvailableTopics`
* Fixed `ChatSubscribeListener`

## 0.3.2
* Topics dialog optimizations

## 0.3.1
* Optimized ChatView: Show error when there is no internet connection available

## 0.3.0
* Fixed ChatUrlOpenedListener
* Added TopicsChangedListener
* Deprecated sync `getChannelConfig` and `getSubscriptionId` methods
* Added ActivityLifecycleListener and removed internal `activity` variable.
* added `isInitialized` method

## 0.2.0
* Added `lockChat` for ChatView
* Optimizations in ChatView
* Automatically call `subscribe` in `init` after getting channel config to prevent potential blocks

## 0.1.13
* Added ability to provide custom activity for Topics Dialog

## 0.1.12
* optimized Topics Dialog

## 0.1.11
* optimized ChatView

## 0.1.10
* added ChatView

## 0.1.9
* catch BadTokenException when showing AppBanner

## 0.1.8
* bug fixes

## 0.1.7
* bug fixes

## 0.1.6
* added new `NotificationReceivedListener` which will be called everytime a notification will be received (in foreground or background)
* app review support

## 0.0.14
* timezone support

## 0.0.13
* fix where launcher activity was not opened sometimes when cold-starting app from notification
* added `setSubscriptionLanguage` and `setSubscriptionCountry`

## 0.0.12
* support big text and big image notification styles

## 0.0.11
* fixes

## 0.0.10
* added `subscribe` and `unsubscribe` methods

## 0.0.9
* make all method async
* deprecate `getAvailableTags` & `getAvailableAttributes` without callback listeners
* add optional parameter `autoRegister` for `init` method (defaults to `true`)
