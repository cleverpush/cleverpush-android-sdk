package com.cleverpush.service;

import static com.cleverpush.Constants.LOG_TAG;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.RemoteViews;

import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.cleverpush.BadgeHelper;
import com.cleverpush.CleverPush;
import com.cleverpush.CleverPushPreferences;
import com.cleverpush.GroupNotificationSoundMode;
import com.cleverpush.Notification;
import com.cleverpush.NotificationAction;
import com.cleverpush.NotificationCarouselItem;
import com.cleverpush.NotificationCategory;
import com.cleverpush.NotificationIconCacheManager;
import com.cleverpush.NotificationOpenedActivity;
import com.cleverpush.NotificationStyle;
import com.cleverpush.R;
import com.cleverpush.Subscription;
import com.cleverpush.util.Logger;
import com.cleverpush.util.NotificationCategorySetUp;
import com.cleverpush.util.SharedPreferencesManager;
import com.cleverpush.util.VoucherCodeUtils;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

public class NotificationService {
  private static NotificationService sInstance;

  private final int GET_BITMAP_TIMEOUT = 20 * 1000;
  private final String  GROUPLESS_SUMMARY_KEY = "cleverpush_group_undefined";
  private final int GROUPLESS_SUMMARY_ID = 0;
  private String summaryNotificationId;
  /**
   * Set only for {@code shouldShowBanner == false}. The group summary is posted on this
   * sound-enabled default-importance channel instead of a high-importance category channel.
   */
  private String noBannerSummaryChannelId;
  /** Group key that matches {@link #noBannerSummaryChannelId}, so the category group keeps one summary. */
  private String noBannerSummaryGroupKey;

  private NotificationService() {

  }

  public static NotificationService getInstance() {
    if (sInstance == null) {
      sInstance = new NotificationService();
    }

    return sInstance;
  }

  private int getDrawableId(Context context, String name) {
    try {
      if (name != null && !name.isEmpty()) {
        return context.getResources().getIdentifier(name, "drawable", context.getPackageName());
      } else {
        return 0;
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in NotificationService getDrawableId: " + e.getLocalizedMessage());
      return 0;
    }
  }

  private int getSmallIcon(Context context) {
    NotificationIconCacheManager.init(context);

    int id = getDrawableId(context, "cleverpush_notification_icon");
    if (id != 0) {
      return id;
    }

    int iconResId = CleverPush.getInstance(context).getDefaultNotificationIcon();
    if (iconResId != 0) {
      return iconResId;
    }

    // Direct reference so R8 resource shrinking cannot strip the fallback icon.
    return R.drawable.default_notification_icon;
  }

  private int getColor(Context context) {
    int colorResId = CleverPush.getInstance(context).getDefaultNotificationColor();
    if (colorResId != 0) {
      return ContextCompat.getColor(context, colorResId);
    }
    return 0;
  }

  private Uri getSoundUri(Context context, Notification notification) {
    Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
    try {
      if (notification.getSoundFilename() != null && !notification.getSoundFilename().isEmpty()) {
        Resources resources = context.getResources();
        String packageName = context.getPackageName();
        int soundId = resources.getIdentifier(notification.getSoundFilename(), "raw", packageName);
        if (soundId != 0) {
          Uri trySoundUri = Uri.parse(ContentResolver.SCHEME_ANDROID_RESOURCE + "://" + packageName + "/" + soundId);
          if (trySoundUri != null) {
            soundUri = trySoundUri;
          }
        }
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while fetching soundUri for push. " + e.getMessage(), e);
    }

    return soundUri;
  }

  private Bitmap getBitmapFromUrl(String strURL) {
    try {
      URL url = new URL(strURL);
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();
      connection.setConnectTimeout(GET_BITMAP_TIMEOUT);
      connection.setReadTimeout(GET_BITMAP_TIMEOUT);
      connection.setDoInput(true);
      connection.connect();
      InputStream input = connection.getInputStream();
      return BitmapFactory.decodeStream(input);
    } catch (Exception exception) {
      Logger.d(LOG_TAG, "NotificationService: Exception while loading image", exception);
      return null;
    }
  }

  private Bitmap getLargeIconBitmapFromUrl(Context context, String strURL) {
    try {
      NotificationIconCacheManager.init(context);
      Bitmap cachedIcon = NotificationIconCacheManager.getIcon(context, strURL);
      if (cachedIcon != null) {
        return cachedIcon;
      }

      URL url = new URL(strURL);
      HttpURLConnection connection = (HttpURLConnection) url.openConnection();
      connection.setConnectTimeout(GET_BITMAP_TIMEOUT);
      connection.setReadTimeout(GET_BITMAP_TIMEOUT);
      connection.setDoInput(true);
      connection.connect();
      InputStream input = connection.getInputStream();
      Bitmap bitmap = BitmapFactory.decodeStream(input);

      if (bitmap != null) {
        NotificationIconCacheManager.cacheIcon(context, strURL, bitmap);
      }

      return bitmap;
    } catch (Exception exception) {
      Logger.d(LOG_TAG, "NotificationService: Exception while loading image", exception);
      return null;
    }
  }

  private Intent getTargetIntent(Context context) {
    Intent targetIntent = new Intent(context, NotificationOpenedActivity.class);
    targetIntent.setFlags(
        Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK
            | Intent.FLAG_ACTIVITY_MULTIPLE_TASK | Intent.FLAG_ACTIVITY_CLEAR_WHEN_TASK_RESET);
    return targetIntent;
  }

  private int getPendingIntentFlags() {
    int flags = PendingIntent.FLAG_UPDATE_CURRENT;
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      flags |= PendingIntent.FLAG_IMMUTABLE;
    }
    return flags;
  }

  private int getDeleteIntentFlags() {
    int flags = PendingIntent.FLAG_ONE_SHOT;
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      flags |= PendingIntent.FLAG_IMMUTABLE;
    }
    return flags;
  }

  private int generateRequestCode() {
    return (int) System.currentTimeMillis();
  }

  private NotificationCompat.Builder createBasicNotification(Context context, String notificationStr,
                                                             String subscriptionStr, Notification notification,
                                                             int requestId) {
    noBannerSummaryChannelId = null;
    noBannerSummaryGroupKey = null;

    String voucherCode = notification.getVoucherCode();
    String iconUrl = notification.getIconUrl();
    String mediaUrl = notification.getMediaUrl();
    String title = VoucherCodeUtils.replaceVoucherCodeString(notification.getTitle(), voucherCode);
    String text = VoucherCodeUtils.replaceVoucherCodeString(notification.getText(), voucherCode);

    Intent targetIntent = this.getTargetIntent(context);
    targetIntent.putExtra("notification", notificationStr);
    targetIntent.putExtra("subscription", subscriptionStr);

    PendingIntent contentIntent =
        PendingIntent.getActivity(context, requestId, targetIntent, this.getPendingIntentFlags());

    NotificationStyle notificationStyle = getNotificationStyle(context);

    Uri soundUri = getSoundUri(context, notification);

    NotificationCompat.Builder notificationBuilder;
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      if (notification.getCategory() != null) {
        NotificationCategory category = notification.getCategory();

        ArrayList<NotificationCategory> notificationCategories = new ArrayList<>();
        notificationCategories.add(category);

        NotificationCategorySetUp.setNotificationCategory(context, notificationCategories);

        String updatedAt = category.getUpdatedAt();
        if (updatedAt != null && !updatedAt.isEmpty()) {
          String sanitizedUpdatedAt = updatedAt.replaceAll("[^a-zA-Z0-9]", "_");
          String channelId = notification.getCategory().getId() + "_" + sanitizedUpdatedAt;
          summaryNotificationId = channelId;
          notificationBuilder = new NotificationCompat.Builder(context, channelId);
        } else {
          summaryNotificationId = category.getId();
          notificationBuilder = new NotificationCompat.Builder(context, summaryNotificationId);
        }
      } else {
        NotificationChannel channel;
        if (notification.notificationChannel != null) {
          channel = (NotificationChannel) notification.notificationChannel;
          summaryNotificationId = channel.getId();
        } else {
          NotificationCategorySetUp.deleteNotificationChannelIfExists(context, "default", "Default");

          int importance = NotificationManager.IMPORTANCE_DEFAULT;
          summaryNotificationId = getDefaultChannelId(context);
          channel = new NotificationChannel(summaryNotificationId, "Default", importance);
        }

        channel.setDescription(channel.getName().toString());

        try {
          AudioAttributes audioAttributes = new AudioAttributes.Builder()
                  .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                  .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                  .build();
          channel.setSound(soundUri, audioAttributes);
        } catch (Exception e) {
          Logger.e("CleverPush", "NotificationService: Error while setting custom sound for push. " + e.getLocalizedMessage(), e);
        }

        NotificationManager notificationManager = context.getSystemService(NotificationManager.class);
        notificationManager.createNotificationChannel(channel);

        notificationBuilder = new NotificationCompat.Builder(context, channel.getId());
      }

    } else {
      notificationBuilder = new NotificationCompat.Builder(context);
    }

    String groupKey = getGroupKeyForCurrentChannel(notification);
    GroupNotificationSoundMode groupSoundMode = getGroupNotificationSoundMode(context);
    boolean suppressSound =
        shouldSuppressGroupSound(groupSoundMode, hasActiveNotificationsInGroup(context, groupKey));

    notificationBuilder = notificationBuilder
        .setContentIntent(contentIntent)
        .setDeleteIntent(this.getNotificationDeleteIntent(context, notification))
        .setContentTitle(title)
        .setContentText(text)
        .setSmallIcon(getSmallIcon(context))
        .setAutoCancel(true)
        .setGroup(groupKey)
        .setSound(suppressSound ? null : soundUri);

    if (suppressSound) {
      // On Android O+ the sound comes from the notification channel and cannot be disabled per
      // notification via setSound. Deferring the alert to the group summary (which never alerts in
      // FIRST_IN_GROUP_ONLY mode) keeps this notification silent without modifying the channel.
      notificationBuilder.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY);
    }

    if (notification.getActions() != null && notification.getActions().length > 0) {
      List<NotificationCompat.Action> actions = new ArrayList<>();

      int maxActions = Math.min(notification.getActions().length, 2); // Limit to 2 buttons

      for (int i = 0; i < maxActions; i++) {
        NotificationAction action = notification.getActions()[i];

        // Create a PendingIntent for the button click
        PendingIntent actionPendingIntent = createActionPendingIntent(context, action, notification, subscriptionStr, i, requestId);

        NotificationCompat.Action notificationAction = new NotificationCompat.Action.Builder(
                getDrawableId(context, action.getIcon()), action.getTitle(), actionPendingIntent)
                .build();
        actions.add(notificationAction);
      }
      for (NotificationCompat.Action action : actions) {
        notificationBuilder.addAction(action);
      }
    }

    if (iconUrl != null && !iconUrl.isEmpty()) {
      try {
        Bitmap icon = getLargeIconBitmapFromUrl(context, iconUrl);
        if (icon != null) {
          notificationBuilder = notificationBuilder.setLargeIcon(icon);
        }
      } catch (Exception exception) {
        Logger.e(LOG_TAG, "NotificationService: Error getting icon", exception);
      }
    }

    boolean hasMedia = mediaUrl != null && !mediaUrl.isEmpty();
    boolean hasText = text != null && text.length() > 0;
    if (notificationStyle == NotificationStyle.BIG_PICTURE || (
        notificationStyle == NotificationStyle.AUTO && hasMedia
    )) {
      try {
        Bitmap media = getBitmapFromUrl(mediaUrl);
        if (media != null) {
          notificationBuilder = notificationBuilder.setStyle(
              new NotificationCompat.BigPictureStyle().bigPicture(media)
          );
        }
      } catch (Exception exception) {
        Logger.e(LOG_TAG, "NotificationService: Error getting media", exception);
      }
    } else if (notificationStyle == NotificationStyle.BIG_TEXT || (
        notificationStyle == NotificationStyle.AUTO && hasText
    )) {
      notificationBuilder = notificationBuilder.setStyle(
          new NotificationCompat.BigTextStyle().bigText(text)
      );
    } else if (notificationStyle == NotificationStyle.TEXT_WITH_IMAGE) {
      RemoteViews remoteViews = this.getTextWithImageViews(context, notification, hasMedia);
      notificationBuilder = notificationBuilder.setStyle(new NotificationCompat.DecoratedCustomViewStyle());
      notificationBuilder = notificationBuilder.setCustomBigContentView(remoteViews);
    }

    // from NotificationExtenderService
    if (notification.getExtender() != null) {
      notificationBuilder.extend(notification.getExtender());
    }

    int effectiveColor = 0;
    NotificationCategory notificationCategory = notification.getCategory();
    if (notificationCategory != null && notificationCategory.getForegroundColor() != null) {
      int parsed = NotificationCategorySetUp.parseColor(notificationCategory.getForegroundColor());
      if (parsed != 0) effectiveColor = parsed;
    }
    if (effectiveColor == 0) {
      effectiveColor = getColor(context);
    }

    if (effectiveColor != 0) {
      notificationBuilder.setColor(effectiveColor);
    }

    applyPresentationOptions(context, notification, notificationBuilder);

    return notificationBuilder;
  }

  /**
   * Applies per-notification alert, banner, and sound choices from a NotificationServiceExtension.
   * Muting also suppresses the heads-up popup and overrides the channel sound, matching Expo.
   * {@code shouldShowBanner == false} uses a sound-enabled default-importance channel for this
   * notification and its group summary. Other presentation channels leave the category summary in place.
   */
  private void applyPresentationOptions(Context context, Notification notification, NotificationCompat.Builder builder) {
    if (notification == null || !notification.hasPresentationOptions()) {
      return;
    }

    boolean playSound = notification.getShouldPlaySound() == null || notification.getShouldPlaySound();
    // Unset shouldShowBanner leaves the category channel in place. Only an explicit true moves it.
    boolean showBanner = notification.resolvesShowBanner();

    if (!playSound) {
      builder.setSilent(true);
      builder.setSound(null);
      builder.setPriority(NotificationCompat.PRIORITY_LOW);
      builder.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        String channelId = ensurePresentationChannel(
            context,
            "cleverpush_presentation_silent",
            "Silent",
            NotificationManager.IMPORTANCE_LOW,
            null
        );
        builder.setChannelId(channelId);
      }
      return;
    }

    if (showBanner) {
      builder.setPriority(NotificationCompat.PRIORITY_HIGH);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Uri soundUri = getSoundUri(context, notification);
        String channelId = ensurePresentationChannel(
            context,
            presentationChannelId("high", soundUri),
            "Banner",
            NotificationManager.IMPORTANCE_HIGH,
            soundUri
        );
        builder.setChannelId(channelId);
      }
    } else if (Boolean.FALSE.equals(notification.getShouldShowBanner())) {
      builder.setPriority(NotificationCompat.PRIORITY_DEFAULT);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Uri soundUri = getSoundUri(context, notification);
        String channelId = ensurePresentationChannel(
            context,
            presentationChannelId("default", soundUri),
            "Alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
            soundUri
        );
        builder.setChannelId(channelId);
        noBannerSummaryChannelId = channelId;
        // Own group so the category summary is not replaced or duplicated.
        noBannerSummaryGroupKey = getGroupKeyForCurrentChannel(notification) + "_" + channelId;
        builder.setGroup(noBannerSummaryGroupKey);
      }
    }
  }

  private String presentationChannelId(String kind, Uri soundUri) {
    if (soundUri == null) {
      return "cleverpush_presentation_" + kind;
    }
    return "cleverpush_presentation_" + kind + "_" + Integer.toHexString(soundUri.toString().hashCode());
  }

  @RequiresApi(api = Build.VERSION_CODES.O)
  private String ensurePresentationChannel(Context context, String channelId, String name, int importance, Uri soundUri) {
    NotificationManager notificationManager = context.getSystemService(NotificationManager.class);
    if (notificationManager != null && notificationManager.getNotificationChannel(channelId) == null) {
      NotificationChannel channel = new NotificationChannel(channelId, name, importance);
      AudioAttributes audioAttributes = null;
      if (soundUri != null) {
        audioAttributes = new AudioAttributes.Builder()
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build();
      } else {
        channel.enableVibration(false);
      }
      channel.setSound(soundUri, audioAttributes);
      notificationManager.createNotificationChannel(channel);
    }
    return channelId;
  }

  private RemoteViews getTextWithImageViews(Context context, Notification notification, boolean hasMedia) {
    RemoteViews expandedView = new RemoteViews(context.getPackageName(), R.layout.notification_text_image_layout);
    String voucherCode = notification.getVoucherCode();
    String title = VoucherCodeUtils.replaceVoucherCodeString(notification.getTitle(), voucherCode);
    String text = VoucherCodeUtils.replaceVoucherCodeString(notification.getText(), voucherCode);

    expandedView.setTextViewText(R.id.notification_title, title);
    expandedView.setTextViewText(R.id.notification_text, text);
    if (hasMedia) {
      try {
        Bitmap media = getBitmapFromUrl(notification.getMediaUrl());
        if (media != null) {
          expandedView.setImageViewBitmap(R.id.notification_image, media);
        }
      } catch (Exception exception) {
        Logger.e(LOG_TAG, "NotificationService getTextWithImageViews: Error getting media", exception);
      }
    }
    return expandedView;
  }

  public static int getRequestId(Context context, Notification notification) {
    // check for existing notifications which have the same tag and should be replaced. If found, use their request code.
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        StatusBarNotification[] activeNotifications = BadgeHelper.getActiveNotifications(context);
        for (StatusBarNotification activeNotification : activeNotifications) {
          if (activeNotification.getTag() != null && notification.getTag() != null && activeNotification.getTag()
              .equals(notification.getTag())) {
            return activeNotification.getId();
          }
        }
      }
    } catch (Exception exception) {
      Logger.d(LOG_TAG, "NotificationService: Exception while getting requestId", exception);
    }

    // We'll generate a random int and use it as the notification's request code.
    Random random = new SecureRandom();
    return random.nextInt();
  }

  NotificationStyle getNotificationStyle(Context context) {
    try {
      SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
      String notificationStyleCode = sharedPreferences.getString(CleverPushPreferences.NOTIFICATION_STYLE, null);
      if (notificationStyleCode != null) {
        return NotificationStyle.lookupByCode(notificationStyleCode);
      }
    } catch (Exception exception) {
      Logger.e(LOG_TAG, "NotificationService getNotificationStyle: Error getting notificationStyleCode", exception);
    }

    return NotificationStyle.AUTO;
  }

  GroupNotificationSoundMode getGroupNotificationSoundMode(Context context) {
    try {
      SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
      String code = sharedPreferences.getString(CleverPushPreferences.GROUP_NOTIFICATION_SOUND_MODE, null);
      if (code != null) {
        GroupNotificationSoundMode mode = GroupNotificationSoundMode.lookupByCode(code);
        if (mode != null) {
          return mode;
        }
      }
    } catch (Exception exception) {
      Logger.e(LOG_TAG, "NotificationService getGroupNotificationSoundMode: Error getting groupNotificationSoundMode",
          exception);
    }

    return GroupNotificationSoundMode.ALL_NOTIFICATIONS;
  }

  boolean shouldSuppressGroupSound(GroupNotificationSoundMode mode, boolean groupHasActiveNotifications) {
    return mode == GroupNotificationSoundMode.FIRST_IN_GROUP_ONLY && groupHasActiveNotifications;
  }

  boolean hasActiveNotificationsInGroup(Context context, String groupKey) {
    if (groupKey == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
      return false;
    }

    try {
      StatusBarNotification[] activeNotifications = BadgeHelper.getActiveNotifications(context);
      return containsActiveGroupChild(activeNotifications, groupKey);
    } catch (Exception exception) {
      Logger.e(LOG_TAG, "NotificationService: Error while checking active notifications in group", exception);
      return false;
    }
  }

  @RequiresApi(api = Build.VERSION_CODES.M)
  boolean containsActiveGroupChild(StatusBarNotification[] activeNotifications, String groupKey) {
    if (activeNotifications == null || groupKey == null) {
      return false;
    }
    for (StatusBarNotification activeNotification : activeNotifications) {
      android.app.Notification active = activeNotification.getNotification();
      if (active == null) {
        continue;
      }
      boolean isGroupSummary = (active.flags & NotificationCompat.FLAG_GROUP_SUMMARY) != 0;
      if (isGroupSummary) {
        continue;
      }
      if (groupKey.equals(active.getGroup())) {
        return true;
      }
    }
    return false;
  }

  enum ShowResult {
    DISPLAYED,
    SKIPPED,
    FAILED
  }

  ShowResult showNotification(Context context, Notification notification, Subscription subscription) {
    if (notification != null && !notification.shouldPresentNotification()) {
      return ShowResult.SKIPPED;
    }

    try {
      String notificationStr = notification.getRawPayload();
      String subscriptionStr = subscription.getRawPayload();

      if (notification.getCarouselLength() > 0 && notification.isCarouselEnabled()) {
        NotificationService.getInstance()
            .createAndShowCarousel(context, notification, notificationStr, subscriptionStr);
      } else {
        NotificationService.getInstance().sendNotification(context, notification, notificationStr, subscriptionStr);
      }
    } catch (Exception exception) {
      Logger.e(LOG_TAG, "NotificationService: Failed to display notification", exception);
      return ShowResult.FAILED;
    }

    try {
      boolean badgeEnabled = notification.getCategory() == null || !notification.getCategory().getBadgeDisabled();
      if (badgeEnabled) {
        BadgeHelper.update(context, CleverPush.getInstance(context).getIncrementBadge());
      }
    } catch (Exception exception) {
      Logger.e(LOG_TAG, "NotificationService: Failed to update badge after displaying notification", exception);
    }

    return ShowResult.DISPLAYED;
  }

  int sendNotification(Context context, Notification notification, String notificationStr, String subscriptionStr) {
    int requestId;
    if (notification.getRequestId() != 0) {
      requestId = notification.getRequestId();
    } else {
      requestId = getRequestId(context, notification);
    }
    NotificationCompat.Builder notificationBuilder = NotificationService.getInstance()
        .createBasicNotification(context, notificationStr, subscriptionStr, notification, requestId);

    android.app.Notification summaryNotification = NotificationService.getInstance()
            .createSummaryNotification (context, notificationStr, subscriptionStr, notification, requestId);

    if (notificationBuilder != null) {
      NotificationManagerCompat.from(context).notify(notification.getTag(), requestId, notificationBuilder.build());
      int perChannelSummaryId = getSummaryIdForCurrentChannel();
      NotificationManagerCompat.from(context).notify(perChannelSummaryId, summaryNotification);
    }
    return requestId;
  }

  private android.app.Notification createSummaryNotification(Context context, String notificationStr,
                                                             String subscriptionStr, Notification notification, int requestId) {
    Intent targetIntent = this.getTargetIntent(context);
    targetIntent.putExtra("notification", notificationStr);
    targetIntent.putExtra("subscription", subscriptionStr);

    PendingIntent contentIntent =
            PendingIntent.getActivity(context, requestId, targetIntent, this.getPendingIntentFlags());

    String voucherCode = notification.getVoucherCode();
    String title = VoucherCodeUtils.replaceVoucherCodeString(notification.getTitle(), voucherCode);
    String text = VoucherCodeUtils.replaceVoucherCodeString(notification.getText(), voucherCode);
    String groupKey = noBannerSummaryGroupKey != null
        ? noBannerSummaryGroupKey
        : getGroupKeyForCurrentChannel(notification);
    String summaryChannelId = noBannerSummaryChannelId != null
        ? noBannerSummaryChannelId
        : summaryNotificationId;
    boolean muteSound = Boolean.FALSE.equals(notification.getShouldPlaySound());
    boolean firstInGroupOnly =
        getGroupNotificationSoundMode(context) == GroupNotificationSoundMode.FIRST_IN_GROUP_ONLY;

    NotificationCompat.Builder builder =
            new NotificationCompat.Builder(context, summaryChannelId)
                    .setContentIntent(contentIntent)
                    .setDeleteIntent(this.getNotificationDeleteIntent(context, notification))
                    .setContentTitle(title)
                    .setContentText(text)
                    .setSmallIcon(getSmallIcon(context))
                    .setAutoCancel(true)
                    .setStyle(new NotificationCompat.InboxStyle()
                            .addLine(title)
                            .addLine(text))
                    .setGroup(groupKey)
                    .setGroupSummary(true)
                    .setSound(muteSound || firstInGroupOnly ? null : getSoundUri(context, notification));

    if (muteSound) {
      builder.setSilent(true);
    } else if (firstInGroupOnly) {
      builder.setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN);
    }

    int effectiveColor = 0;
    NotificationCategory notificationCategory = notification.getCategory();
    if (notificationCategory != null && notificationCategory.getForegroundColor() != null) {
      int parsed = NotificationCategorySetUp.parseColor(notificationCategory.getForegroundColor());
      if (parsed != 0) effectiveColor = parsed;
    }
    if (effectiveColor == 0) {
      effectiveColor = getColor(context);
    }

    if (effectiveColor != 0) {
      builder.setColor(effectiveColor);
    }

    return builder.build();
  }

  private int getSummaryIdForCurrentChannel() {
    String key = noBannerSummaryGroupKey != null ? noBannerSummaryGroupKey : summaryNotificationId;
    if (key == null || key.isEmpty()) {
      key = "default";
    }
    return key.hashCode();
  }

  private String getGroupKeyForCurrentChannel(Notification notification) {
    try {
      String groupId;
      if (notification.getCategory() != null) {
        groupId = notification.getCategory().getId();
      } else {
        groupId = "default";
      }

      String groupKey = (groupId != null && !groupId.isEmpty())
              ? ("cleverpush_group_" + groupId)
              : GROUPLESS_SUMMARY_KEY;

      return groupKey;
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while fetching group key for push", e);
      return GROUPLESS_SUMMARY_KEY;
    }
  }

  int createAndShowCarousel(Context context, Notification message, String notificationStr, String subscriptionStr) {
    int requestId;
    if (message.getRequestId() != 0) {
      requestId = message.getRequestId();
    } else {
      requestId = getRequestId(context, message);
    }
    createAndShowCarousel(context, message, notificationStr, subscriptionStr, 0, requestId);
    return requestId;
  }

  void createAndShowCarousel(Context context, Notification message, String notificationStr, String subscriptionStr,
                             int targetIndex, int requestId) {
    Logger.d(LOG_TAG, "NotificationService: createAndShowCarousel");
    NotificationCompat.Builder builder =
        createBasicNotification(context, notificationStr, subscriptionStr, message, requestId);
    if (builder != null) {
      android.app.Notification notification = builder.build();

      notification.bigContentView =
          getCarouselImage(context, message, notificationStr, subscriptionStr, targetIndex, requestId);

      builder.setDeleteIntent(getCarouselNotificationDeleteIntent(context, message, notificationStr, subscriptionStr));

      NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
      if (manager != null) {
        manager.notify(message.getTag(), requestId, notification);
      }
    }
  }

  private PendingIntent getNotificationDeleteIntent(Context context, Notification notification) {
    try {
      Intent delIntent = new Intent(context, NotificationDismissIntentService.class);

      try {
        delIntent.putExtra("notification", notification);
      } catch (Exception exception) {
        Logger.e(LOG_TAG, "NotificationService: Error with delete intent", exception);
      }

      return PendingIntent.getService(context, this.generateRequestCode(), delIntent, this.getDeleteIntentFlags());
    } catch (Exception e) {
      Logger.e(LOG_TAG, "getNotificationDeleteIntent: Error with delete intent", e);
      return null;
    }
  }

  private PendingIntent getCarouselNotificationDeleteIntent(Context context, Notification message,
                                                            String notificationStr, String subscriptionStr) {
    Intent delIntent = new Intent(context, CarouselNotificationIntentService.class);
    delIntent.setAction(CarouselNotificationIntentService.ACTION_NOTIFICATION_DELETE);

    HashMap<String, String> data = new HashMap<>();
    data.put("notification", notificationStr);
    data.put("subscription", subscriptionStr);

    delIntent.putExtra("notification", message);
    delIntent.putExtra("data", data);

    return PendingIntent.getService(context, this.generateRequestCode(), delIntent, this.getDeleteIntentFlags());
  }

  private RemoteViews getCarouselImage(Context context, Notification message, String notificationStr,
                                       String subscriptionStr, int currentIndex, int requestId) {
    RemoteViews contentView = null;

    contentView = new RemoteViews(context.getPackageName(), R.layout.notification_carousel_layout);

    setBasicNotificationData(message, contentView);

    if (message != null && message.getCarouselLength() > 0) {
      contentView.setViewVisibility(R.id.big_picture, View.VISIBLE);

      if (message.getCarouselLength() > 1) {
        contentView.setViewVisibility(R.id.next_button, View.VISIBLE);
        contentView.setViewVisibility(R.id.prev_button, View.VISIBLE);
      }

      NotificationCarouselItem[] elements = message.getCarouselItems();
      if (currentIndex < elements.length) {
        NotificationCarouselItem item = elements[currentIndex];

        String imageFileName = getImageFileName(item.getMediaUrl());
        Bitmap bitmap = loadImageFromDisc(context, imageFileName);

        if (bitmap == null) {
          downloadCarouselImages(context, message);
          bitmap = loadImageFromDisc(context, imageFileName);
        }

        if (bitmap != null) {
          contentView.setImageViewBitmap(R.id.big_picture, bitmap);
        }

        contentView.setOnClickPendingIntent(
            R.id.big_picture,
            getCarouselImageClickPendingIntent(context, message, notificationStr, subscriptionStr, item, requestId)
        );

        contentView.setOnClickPendingIntent(
            R.id.next_button,
            getNavigationPendingIntent(context, message, notificationStr, subscriptionStr,
                message.getNextCarouselIndex(currentIndex), requestId)
        );

        contentView.setOnClickPendingIntent(
            R.id.prev_button,
            getNavigationPendingIntent(context, message, notificationStr, subscriptionStr,
                 message.getPreviousCarouselIndex(currentIndex), requestId)
        );
      }
    }

    return contentView;
  }

  private PendingIntent getNavigationPendingIntent(Context context, Notification message, String notificationStr,
                                                   String subscriptionStr, int targetIndex, int requestId) {
    Logger.i(LOG_TAG, "NotificationService: getNavigationPendingIntent");

    Intent intent = new Intent(context, CarouselNotificationIntentService.class);
    intent.setAction(CarouselNotificationIntentService.ACTION_CAROUSEL_IMG_CHANGE);

    intent.putExtra("carouselIndex", targetIndex);
    intent.putExtra("notificationId", requestId);
    intent.putExtra("notification", message);

    HashMap<String, String> data = new HashMap<>();
    data.put("notification", notificationStr);
    data.put("subscription", subscriptionStr);
    intent.putExtra("data", data);

    return PendingIntent.getService(context, requestId, intent, this.getPendingIntentFlags());
  }

  private PendingIntent getCarouselImageClickPendingIntent(Context context, Notification message,
                                                           String notificationStr, String subscriptionStr,
                                                           NotificationCarouselItem element, int requestId) {
    Bundle bundle = new Bundle();
    bundle.putInt("notificationId", requestId);
    bundle.putSerializable("notification", message);

    Intent targetIntent = this.getTargetIntent(context);

    targetIntent.putExtra("notification", notificationStr);
    targetIntent.putExtra("subscription", subscriptionStr);

    return PendingIntent.getActivity(context, this.generateRequestCode(), targetIntent, this.getPendingIntentFlags());
  }

  private void setBasicNotificationData(Notification notification, RemoteViews contentView) {
    if (notification != null && contentView != null) {
      String voucherCode = notification.getVoucherCode();
      String title = VoucherCodeUtils.replaceVoucherCodeString(notification.getTitle(), voucherCode);
      String text = VoucherCodeUtils.replaceVoucherCodeString(notification.getText(), voucherCode);

      contentView.setTextViewText(R.id.notification_title, title);
      contentView.setTextViewText(R.id.notification_text, text);
    }
  }

  private static String getImageFileName(String url) {
    if (url == null) {
      return null;
    }

    return url.substring(url.lastIndexOf('/') + 1);
  }

  private static Bitmap scaleBitmapAndKeepRation(Bitmap targetBmp, int reqWidthInPixels, int reqHeightInPixels) {
    Matrix matrix = new Matrix();
    matrix.setRectToRect(new RectF(0, 0, targetBmp.getWidth(), targetBmp.getHeight()),
        new RectF(0, 0, reqWidthInPixels, reqHeightInPixels), Matrix.ScaleToFit.CENTER);
    return Bitmap.createBitmap(targetBmp, 0, 0, targetBmp.getWidth(), targetBmp.getHeight(), matrix, true);
  }

  private static void downloadCarouselImages(Context context, Notification message) {
    if (context != null && message != null) {
      NotificationCarouselItem[] NotificationCarouselItems = message.getCarouselItems();
      if (NotificationCarouselItems != null) {
        for (NotificationCarouselItem element : NotificationCarouselItems) {
          FileOutputStream fileOutputStream = null;
          try {
            if (element != null) {
              URL imageURL = new URL(element.getMediaUrl());
              Bitmap bitmap = BitmapFactory.decodeStream(imageURL.openStream());

              DisplayMetrics displayMetrics = context.getResources().getDisplayMetrics();
              int ivWidth = displayMetrics.widthPixels;

              bitmap = scaleBitmapAndKeepRation(bitmap, ivWidth, 90);

              String imageUrl = element.getMediaUrl();
              String fileName = getImageFileName(imageUrl);

              if (!TextUtils.isEmpty(fileName)) {
                if (bitmap != null) {
                  fileOutputStream = context.openFileOutput(fileName, Context.MODE_PRIVATE);
                  bitmap.compress(Bitmap.CompressFormat.PNG, 100, fileOutputStream);
                  fileOutputStream.close();
                }
              }
            }
          } catch (IOException e) {
            Logger.e(LOG_TAG, "NotificationService: Error while downloading carousel images", e);
          } finally {
            if (fileOutputStream != null) {
              try {
                fileOutputStream.close();
              } catch (IOException e) {
                Logger.e(LOG_TAG, "NotificationService: Error while closing fileOutputStream", e);
              }
            }
          }
        }
      }
    }
  }

  private static Bitmap loadImageFromDisc(Context context, String fileName) {
    Bitmap bitmap = null;

    File imageFile = context.getFileStreamPath(fileName);
    if (imageFile.exists()) {
      InputStream inputStream = null;
      try {
        inputStream = context.openFileInput(fileName);
        bitmap = BitmapFactory.decodeStream(inputStream);
        inputStream.close();
      } catch (FileNotFoundException e) {
        Logger.e(LOG_TAG, "NotificationService: loadImageFromDisc FileNotFoundException", e);
      } catch (IOException e) {
        Logger.e(LOG_TAG, "NotificationService: loadImageFromDisc IOException", e);
      } finally {
        if (inputStream != null) {
          try {
            inputStream.close();
          } catch (IOException e) {
            Logger.e(LOG_TAG, "NotificationService: Error while closing inputStream", e);
          }
        }
      }
    }

    return bitmap;
  }

  private PendingIntent createActionPendingIntent(Context context, NotificationAction action, Notification notification, String subscriptionStr, int actionIndex, int requestId) {
    Intent actionIntent = getTargetIntent(context);
    Notification actionNotification = notification.copy();
    if (action.getUrl() != null && !action.getUrl().isEmpty()) {
      actionNotification.setUrl(action.getUrl());
    }
    String notificationStr = new Gson().toJson(actionNotification);
    actionIntent.putExtra("actionIndex", String.valueOf(actionIndex));
    actionIntent.putExtra("notificationId", requestId);
    actionIntent.putExtra("notification", notificationStr);
    actionIntent.putExtra("subscription", subscriptionStr);

    int requestCode = generateRequestCode();

    return PendingIntent.getActivity(context, requestCode, actionIntent, this.getPendingIntentFlags());
  }

  private String getDefaultChannelId(Context context) {
    String channelId = "default";
    try {
      SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
      String notificationChannelUpdatedAt = sharedPreferences.getString(CleverPushPreferences.NOTIFICATION_CHANNEL_UPDATED_AT, null);

      Map<String, String> notificationChannelUpdatedAtMap;
      if (notificationChannelUpdatedAt != null) {
        Type type = new TypeToken<Map<String, String>>() {}.getType();
        notificationChannelUpdatedAtMap = new Gson().fromJson(notificationChannelUpdatedAt, type);
      } else {
        notificationChannelUpdatedAtMap = new HashMap<>();
      }

      String existingUpdatedAt = notificationChannelUpdatedAtMap.get("default");

      if (existingUpdatedAt == null) {
        SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

        String currentIsoDate = isoFormat.format(new Date());
        notificationChannelUpdatedAtMap.put("default", currentIsoDate);

        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(CleverPushPreferences.NOTIFICATION_CHANNEL_UPDATED_AT, new Gson().toJson(notificationChannelUpdatedAtMap));
        editor.apply();

        existingUpdatedAt = currentIsoDate;
      }

      String sanitizedUpdatedAt = existingUpdatedAt.replaceAll("[^a-zA-Z0-9]", "_");
      channelId = "default_" + sanitizedUpdatedAt;
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while getting default channelId. " + e.getMessage(), e);
    }

    return channelId;
  }

  public static boolean isNotificationChannelExists(Context context, String channelId) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
      NotificationChannel channel = notificationManager.getNotificationChannel(channelId);
      return channel != null;
    }
    return true;
  }

}
