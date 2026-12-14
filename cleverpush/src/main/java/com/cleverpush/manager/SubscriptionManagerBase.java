package com.cleverpush.manager;

import static com.cleverpush.Constants.LOG_TAG;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import com.cleverpush.CleverPush;
import com.cleverpush.CleverPushHttpClient;
import com.cleverpush.CleverPushPreferences;
import com.cleverpush.listener.SubscribedCallbackListener;
import com.cleverpush.util.Logger;
import com.cleverpush.util.SharedPreferencesManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

abstract class SubscriptionManagerBase implements SubscriptionManager {
  protected volatile JSONObject lastChannelConfig;
  Context context;
  SubscriptionManagerType type;

  SubscriptionManagerBase(Context context, SubscriptionManagerType type) {
    this.context = context;
    this.type = type;
  }

  /**
   * Hook for platform-specific push-token regeneration. Default is a no-op;
   * platforms that support deleting/refreshing their push token (e.g. FCM)
   * should override this and use {@link #lastChannelConfig} to obtain any
   * platform-specific config (sender id, app id, ...).
   */
  protected void regeneratePushToken() {
    // no-op by default
  }

  void syncSubscription(String token, SubscribedCallbackListener subscribedListener) {
    syncSubscription(token, subscribedListener, null);
  }

  void syncSubscription(String token, SubscribedCallbackListener subscribedListener, String senderId) {
    syncSubscription(token, subscribedListener, senderId, false);
  }

  void syncSubscription(String token, SubscribedCallbackListener subscribedListener, String senderId, boolean isRetry) {
    Logger.d(LOG_TAG, "syncSubscription");
    SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(this.context);
    if (this.type == SubscriptionManagerType.ADM) {
      sharedPreferences.edit().putString(CleverPushPreferences.ADM_TOKEN, token).apply();
    } else if (this.type == SubscriptionManagerType.HMS) {
      sharedPreferences.edit().putString(CleverPushPreferences.HMS_TOKEN, token).apply();
    } else {
      sharedPreferences.edit().putString(CleverPushPreferences.FCM_TOKEN, token).apply();
    }

    String channelId = sharedPreferences.getString(CleverPushPreferences.CHANNEL_ID, null);
    String subscriptionId = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_ID, null);
    String deviceId = sharedPreferences.getString(CleverPushPreferences.DEVICE_ID, null);
    if (channelId == null || channelId.trim().isEmpty()) {
      Logger.w(LOG_TAG, "syncSubscription: Channel ID is null or empty.");
      if (subscribedListener != null) {
        subscribedListener.onFailure(
                new IllegalStateException("Channel ID is null or empty."));
      }
      return;
    }

    String language = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_LANGUAGE, null);
    String country = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_COUNTRY, null);
    TimeZone timeZone = TimeZone.getDefault();

    Set<String> topics = null;
    if (sharedPreferences.contains(CleverPushPreferences.SUBSCRIPTION_TOPICS)) {
      topics = sharedPreferences.getStringSet(CleverPushPreferences.SUBSCRIPTION_TOPICS, null);
    }

    int topicsVersion = sharedPreferences.getInt(CleverPushPreferences.SUBSCRIPTION_TOPICS_VERSION, 0) + 1;

    String fetchedAppVersion = "";
    if (this.context != null) {
      try {
        PackageInfo pInfo = this.context.getPackageManager().getPackageInfo(this.context.getPackageName(), 0);
        fetchedAppVersion = pInfo.versionName != null ? pInfo.versionName : "";
      } catch (PackageManager.NameNotFoundException e) {
        Logger.e(LOG_TAG, "Error in syncSubscription for fetching appVersion.", e);
      }
    }
    final String appVersion = fetchedAppVersion;

    Set<String> pianoSegments = null;
    if (sharedPreferences.contains(CleverPushPreferences.SUBSCRIPTION_PIANO_SEGMENTS)) {
      pianoSegments = sharedPreferences.getStringSet(CleverPushPreferences.SUBSCRIPTION_PIANO_SEGMENTS, null);
    }

    Set<String> subscriptionTags = null;
    if (sharedPreferences.contains(CleverPushPreferences.SUBSCRIPTION_TAGS)) {
      subscriptionTags = sharedPreferences.getStringSet(CleverPushPreferences.SUBSCRIPTION_TAGS, null);
    }

    JSONObject subscriptionAttributes = null;
    if (sharedPreferences.contains(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES)) {
      String jsonString = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES, null);
      if (jsonString != null && !jsonString.isEmpty()) {
        try {
          JSONObject parsedAttributes = new JSONObject(jsonString);
          if (parsedAttributes.length() > 0) {
            subscriptionAttributes = parsedAttributes;
          }
        } catch (JSONException e) {
          Logger.e(LOG_TAG, "Error parsing subscription attributes for syncSubscription.", e);
        }
      }
    }

    JSONObject jsonBody = new JSONObject();
    try {
      if (this.type == SubscriptionManagerType.ADM) {
        jsonBody.put("admToken", token);
      } else if (this.type == SubscriptionManagerType.HMS) {
        jsonBody.put("hmsToken", token);
        jsonBody.put("hmsId", senderId);
      } else {
        jsonBody.put("fcmToken", token);
        jsonBody.put("fcmId", senderId);
      }
      if (subscriptionId != null) {
        jsonBody.put("subscriptionId", subscriptionId);
      } else {
        Logger.d(LOG_TAG, "syncSubscription: There is no subscription for CleverPush SDK.");
      }
      jsonBody.put("platformName", "Android");
      jsonBody.put("platformVersion", Build.VERSION.RELEASE);
      jsonBody.put("browserType", "SDK");
      jsonBody.put("browserVersion", CleverPush.SDK_VERSION);
      jsonBody.put("appVersion", appVersion);
      if (language != null) {
        jsonBody.put("language", language);
      }
      if (country != null) {
        jsonBody.put("country", country);
      }
      if (timeZone != null && timeZone.getID() != null) {
        jsonBody.put("timezone", timeZone.getID());
      }
      if (deviceId != null) {
        jsonBody.put("deviceId", deviceId);
      }
      boolean excludeTopicsAndTagsFromSync = isExcludingTopicsAndTagsFromSync();
      if (excludeTopicsAndTagsFromSync) {
        Logger.d(LOG_TAG, "syncSubscription: excluding topics, topicsVersion, and tags from the sync request.");
      }
      if (topics != null && !excludeTopicsAndTagsFromSync) {
        jsonBody.put("topics", new JSONArray(topics));
        jsonBody.put("topicsVersion", topicsVersion);
      }
      if (pianoSegments != null) {
        jsonBody.put("pianoSegments", new JSONArray(pianoSegments));
      }
      if (subscriptionTags != null && !excludeTopicsAndTagsFromSync) {
        jsonBody.put("tags", new JSONArray(subscriptionTags));
      }
      if (subscriptionAttributes != null) {
        jsonBody.put("customAttributes", subscriptionAttributes);
      }
      jsonBody.put("hasNotificationPermission", CleverPush.getInstance(CleverPush.context).areNotificationsEnabled());
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error creating syncSubscription(/subscription/sync/) request parameter", e);
    }

    CleverPushHttpClient.postWithRetry("/subscription/sync/" + channelId, jsonBody, new CleverPushHttpClient.ResponseHandler() {
      @Override
      public void onSuccess(String response) {
        try {
          Logger.d(LOG_TAG, "sync response: " + response);
          JSONObject responseJson = new JSONObject(response);
          String newSubscriptionId = null;
          if (responseJson.has("id")) {
            newSubscriptionId = responseJson.getString("id");
            String oldSubscriptionId = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_ID, null);
            boolean isSubscriptionChanged = !newSubscriptionId.equalsIgnoreCase(oldSubscriptionId);
            CleverPush.getInstance(CleverPush.context).setSubscriptionChanged(isSubscriptionChanged);
            // Check if SUBSCRIPTION_CREATED_AT is set, if not, initialize it
            long subscriptionCreatedAt = sharedPreferences.getLong(CleverPushPreferences.SUBSCRIPTION_CREATED_AT, 0);
            if (subscriptionCreatedAt == 0 || isSubscriptionChanged) {
              sharedPreferences.edit()
                      .putLong(CleverPushPreferences.SUBSCRIPTION_CREATED_AT, (int) (System.currentTimeMillis() / 1000L))
                      .apply();
            }
            sharedPreferences.edit().putString(CleverPushPreferences.SUBSCRIPTION_ID, newSubscriptionId).apply();
            if (SubscriptionManagerBase.this.type == SubscriptionManagerType.FCM && senderId != null) {
              // Remember which channel fcmId the backend now has for this subscription
              sharedPreferences.edit().putString(CleverPushPreferences.SYNCED_FCM_SENDER_ID, senderId).apply();
            }
            sharedPreferences.edit()
                    .putInt(CleverPushPreferences.SUBSCRIPTION_LAST_SYNC, (int) (System.currentTimeMillis() / 1000L))
                    .apply();
            if (!appVersion.isEmpty()) {
              sharedPreferences.edit()
                      .putString(CleverPushPreferences.SUBSCRIPTION_APP_VERSION, appVersion)
                      .apply();
            }
          }

          handleRegeneratePushTokenRequestedAt(sharedPreferences, responseJson);
          if (responseJson.has("topics")) {
            JSONArray topicsArray = responseJson.getJSONArray("topics");
            List<String> topicIds = new ArrayList<>();
            if (topicsArray != null) {
              for (int i = 0; i < topicsArray.length(); i++) {
                String topicId = topicsArray.getString(i);
                if (topicId != null) {
                  topicIds.add(topicId);
                }
              }
            }
            if (!CleverPush.isSubscribeForTopicsDialog()) {
              sharedPreferences.edit().putStringSet(CleverPushPreferences.SUBSCRIPTION_TOPICS, new HashSet<>(topicIds))
                      .apply();
            } else {
              CleverPush.setIsSubscribeForTopicsDialog(false);
            }

            if (responseJson.has("topicsVersion")) {
              int topicsVersion = responseJson.getInt("topicsVersion");
              if (topicsVersion > 0) {
                sharedPreferences.edit().putInt(CleverPushPreferences.SUBSCRIPTION_TOPICS_VERSION, topicsVersion)
                        .apply();
              }
            }
          }

          if (responseJson.has("tags")) {
            JSONArray tagsArray = responseJson.getJSONArray("tags");
            List<String> tagIds = new ArrayList<>();
            if (tagsArray != null) {
              for (int i = 0; i < tagsArray.length(); i++) {
                String tagId = tagsArray.getString(i);
                if (tagId != null) {
                  tagIds.add(tagId);
                }
              }
            }

            sharedPreferences.edit().putStringSet(CleverPushPreferences.SUBSCRIPTION_TAGS, new HashSet<>(tagIds))
                    .apply();
          }

          if (newSubscriptionId != null) {
            if (subscribedListener != null) {
              subscribedListener.onSuccess(newSubscriptionId);
            }
          }
        } catch (Throwable throwable) {
          Logger.e(LOG_TAG, "Error in syncSubscription request's onSuccess.", throwable);
        }
      }

      @Override
      public void onFailure(int statusCode, String response, Throwable throwable) {
        if ((statusCode == 404 || statusCode == 410) && !isRetry) {
          sharedPreferences.edit().remove(CleverPushPreferences.SUBSCRIPTION_ID).apply();
          syncSubscription(token, subscribedListener, senderId, true);
          return;
        }
        if (subscribedListener != null) {
          subscribedListener.onFailure(throwable);
        }
        if (throwable != null) {
          Logger.e(LOG_TAG, "Failed while sync subscription request." +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response +
                  "\nError: " + throwable.getMessage()
          );
        } else {
          Logger.e(LOG_TAG, "Failed while sync subscription request." +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response
          );
        }
      }
    });
  }

  /**
   * @return {@code true} when the host app asked sync to omit topics, topicsVersion, and tags.
   *         Failures fall back to {@code false} so the existing payload is preserved.
   */
  private boolean isExcludingTopicsAndTagsFromSync() {
    if (this.context == null) {
      return false;
    }
    try {
      CleverPush cleverPush = CleverPush.getInstance(this.context);
      return cleverPush != null && cleverPush.isExcludeTopicsAndTagsFromSync();
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error reading excludeTopicsAndTagsFromSync.", e);
      return false;
    }
  }

  public SubscriptionManagerType getType() {
    return this.type;
  }

  @Override
  public void checkChangedPushToken(JSONObject channelConfig) {
    this.checkChangedPushToken(channelConfig, null);
  }

  /**
   * Handles the {@code regeneratePushTokenRequestedAt} value returned by
   * {@code /subscription/sync/}. If the server value differs from the
   * locally stored value, the new value is persisted and
   * {@link #regeneratePushToken()} is triggered.
   *
   * If the field is missing, invalid, or unchanged, no action is taken.
   */
  private void handleRegeneratePushTokenRequestedAt(SharedPreferences sharedPreferences, JSONObject responseJson) {
    try {
      if (!responseJson.has("regeneratePushTokenRequestedAt")) {
        return;
      }

      String serverRequestedAt = responseJson.optString("regeneratePushTokenRequestedAt", null);

      if (serverRequestedAt == null
              || serverRequestedAt.isEmpty()
              || "null".equalsIgnoreCase(serverRequestedAt)) {
        return;
      }

      String localRequestedAt = sharedPreferences.getString(
              CleverPushPreferences.REGENERATE_PUSH_TOKEN_REQUESTED_AT,
              null
      );

      if (serverRequestedAt.equals(localRequestedAt)) {
        return;
      }

      sharedPreferences.edit()
              .putString(
                      CleverPushPreferences.REGENERATE_PUSH_TOKEN_REQUESTED_AT,
                      serverRequestedAt
              )
              .apply();

      Logger.d(LOG_TAG, "regeneratePushTokenRequestedAt changed (local=" + localRequestedAt
              + ", server=" + serverRequestedAt + "), regenerating push token.");

      regeneratePushToken();

    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in handleRegeneratePushTokenRequestedAt", e);
    }
  }

}
