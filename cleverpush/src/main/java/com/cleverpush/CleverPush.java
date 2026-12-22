package com.cleverpush;

import static com.cleverpush.Constants.IABTCF_VendorConsent_POSITION;
import static com.cleverpush.Constants.IABTCF_VendorConsents;
import static com.cleverpush.Constants.LOG_TAG;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.StatusBarNotification;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.annotation.StyleRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Observer;

import com.cleverpush.banner.AppBannerModule;
import com.cleverpush.beacon.BeaconConfig;
import com.cleverpush.beacon.BeaconManager;
import com.cleverpush.database.DatabaseClient;
import com.cleverpush.database.TableBannerTrackEvent;
import com.cleverpush.listener.ActivityInitializedListener;
import com.cleverpush.listener.AppBannerClosedListener;
import com.cleverpush.listener.AppBannerOpenedListener;
import com.cleverpush.listener.AppBannerShownListener;
import com.cleverpush.listener.AppBannersListener;
import com.cleverpush.listener.BeaconDetectedListener;
import com.cleverpush.listener.ChannelAttributesListener;
import com.cleverpush.listener.ChannelConfigListener;
import com.cleverpush.listener.ChannelTagsListener;
import com.cleverpush.listener.ChannelTopicsListener;
import com.cleverpush.listener.ChatSubscribeListener;
import com.cleverpush.listener.ChatUrlOpenedListener;
import com.cleverpush.listener.CompletionFailureListener;
import com.cleverpush.listener.CompletionListener;
import com.cleverpush.listener.DeviceTokenListener;
import com.cleverpush.listener.InitializeListener;
import com.cleverpush.listener.LogListener;
import com.cleverpush.listener.NotificationOpenedCallbackListener;
import com.cleverpush.listener.NotificationOpenedListenerBase;
import com.cleverpush.listener.NotificationReceivedCallbackListener;
import com.cleverpush.listener.NotificationReceivedListenerBase;
import com.cleverpush.listener.NotificationsCallbackListener;
import com.cleverpush.listener.SessionListener;
import com.cleverpush.listener.StopCampaignListener;
import com.cleverpush.listener.SubscribeConsentListener;
import com.cleverpush.listener.SubscribedCallbackListener;
import com.cleverpush.listener.SubscribedListener;
import com.cleverpush.listener.TopicsChangedListener;
import com.cleverpush.listener.TopicsDialogListener;
import com.cleverpush.listener.TrackingConsentListener;
import com.cleverpush.listener.UnsubscribedListener;
import com.cleverpush.listener.WebViewClientListener;
import com.cleverpush.manager.SubscriptionManager;
import com.cleverpush.manager.SubscriptionManagerADM;
import com.cleverpush.manager.SubscriptionManagerFCM;
import com.cleverpush.manager.SubscriptionManagerHMS;
import com.cleverpush.mapper.Mapper;
import com.cleverpush.mapper.SubscriptionToListMapper;
import com.cleverpush.responsehandlers.ChannelConfigFromBundleIdResponseHandler;
import com.cleverpush.responsehandlers.ChannelConfigFromChannelIdResponseHandler;
import com.cleverpush.responsehandlers.MarkSubscriptionAsTestResponseHandler;
import com.cleverpush.responsehandlers.SetSubscriptionAttributeResponseHandler;
import com.cleverpush.responsehandlers.SetSubscriptionTopicsResponseHandler;
import com.cleverpush.responsehandlers.StopCampaignResponseHandler;
import com.cleverpush.responsehandlers.TrackEventResponseHandler;
import com.cleverpush.responsehandlers.TrackSessionStartResponseHandler;
import com.cleverpush.responsehandlers.TriggerFollowUpEventResponseHandler;
import com.cleverpush.responsehandlers.UnsubscribeResponseHandler;
import com.cleverpush.service.StoredNotificationsCursor;
import com.cleverpush.service.StoredNotificationsService;
import com.cleverpush.service.TagsMatcher;
import com.cleverpush.util.BroadcastReceiverUtils;
import com.cleverpush.util.DarkModeHelper;
import com.cleverpush.util.BackgroundLocationPermissionDialog;
import com.cleverpush.util.Logger;
import com.cleverpush.util.MetaDataUtils;
import com.cleverpush.util.NotificationCategorySetUp;
import com.cleverpush.util.SharedPreferencesManager;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.common.api.GoogleApiClient;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingClient;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.huawei.hms.api.HuaweiApiAvailability;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TimeZone;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CleverPush {

  public static final String SDK_VERSION = "1.35.38";

  private static CleverPush instance;
  private static boolean isSubscribeForTopicsDialog = false;

  public static Context context;

  private NotificationReceivedListenerBase notificationReceivedListener;
  private NotificationOpenedListenerBase notificationOpenedListener;
  private SubscribedListener subscribedListener;
  private ChatUrlOpenedListener chatUrlOpenedListener;
  private ChatSubscribeListener chatSubscribeListener;
  private TopicsChangedListener topicsChangedListener;
  private AppBannerShownListener appBannerShownListener;
  private AppBannerOpenedListener appBannerOpenedListener;
  private Collection<SubscribedListener> getSubscriptionIdListeners = new ArrayList<>();
  private static Collection<ChannelConfigListener> getChannelConfigListeners = new ArrayList<>();
  private final Collection<NotificationOpenedResult> unprocessedOpenedNotifications = new ArrayList<>();
  private SessionListener sessionListener;
  private WebViewClientListener webViewClientListener;
  private GoogleApiClient googleApiClient;
  private final ArrayList<Geofence> geofenceList = new ArrayList<>();
  private final Map<String, Boolean> autoAssignSessionsCounted = new HashMap<>();
  private List<TriggeredEvent> pendingAppBannerEvents = new ArrayList<>();
  private String pendingShowAppBannerId = null;
  private String pendingShowAppBannerNotificationId = null;
  private String currentPageUrl;
  private AppBannerModule appBannerModule;
  private boolean appBannersDisabled = false;
  private boolean isAppOpen = false;
  private Boolean pendingAppBannerTrackingEnabled = null;
  private long notificationOpenedActivityDestroyedAt = 0;

  private String channelId;
  private String subscriptionId = null;
  private static JSONObject channelConfig = null;
  private boolean subscriptionInProgress = false;
  private static boolean initialized = false;
  private int brandingColor;
  private boolean pendingRequestLocationPermissionCall = false;
  private boolean pendingInitFeaturesCall = false;
  private ArrayList<PageView> pendingPageViews = new ArrayList<>();

  private int sessionVisits = 0;
  private long sessionStartedTimestamp = 0;

  private boolean trackingConsentRequired = false;
  private boolean hasTrackingConsent = false;
  private boolean hasTrackingConsentCalled = false;
  private Collection<TrackingConsentListener> trackingConsentListeners = new ArrayList<>();

  private boolean subscribeConsentRequired = false;
  private boolean hasSubscribeConsent = false;
  private boolean hasSubscribeConsentCalled = false;
  private Collection<SubscribeConsentListener> subscribeConsentListeners = new ArrayList<>();

  private boolean autoClearBadge = false;
  public boolean isShowDraft = false;
  private boolean ignoreDisabledNotificationPermission = false;
  private boolean keepTargetingDataOnUnsubscribe = false;

  private boolean developmentMode = false;

  private boolean disableNightModeAdaption = false;

  private boolean showingTopicsDialog = false;
  private boolean confirmAlertShown = false;
  private boolean topicsDialogShowWhenNewAdded = false;
  private Runnable topicBulkActionsUpdater;
  private InitializeListener initializeListener;

  private AddSubscriptionTags addSubscriptionTagsHelper;
  private RemoveSubscriptionTags removeSubscriptionTagsHelper;
  private RemoveSubscriptionAttributes removeSubscriptionAttributesHelper;

  private Activity customActivity = null;

  private final String DATE_FORMAT_ISO = "yyyy-MM-dd HH:mm:ss z";
  private final int SYNC_SUBSCRIPTION_INTERVAL = 3 * 60 * 60 * 24;
  private final long SECONDS_PER_DAY = 60 * 60 * 24;
  private final long MILLISECONDS_PER_SECOND = 1000;

  private boolean pendingRequestNotificationPermissionCall = false;
  private SubscribedCallbackListener pendingSubscribeCallbackListener = null;

  public static BroadcastReceiver broadcastReceiverHandler = new BroadcastReceiverHandler();
  private PendingIntent geofencePendingIntent;
  private GeofencingClient geofencingClient;
  private BeaconDetectedListener pendingBeaconDetectedListener;
  private boolean beaconInitDeferred = false;
  private String authorizerToken;
  private boolean isSubscriptionChanged = false;
  private IabTcfMode iabTcfMode = null;
  private int trackEventRetentionDays = 90;
  private boolean autoResubscribe = false;
  private boolean autoRequestNotificationPermission = true;
  private boolean isSessionStartCalled = false;
  private boolean customNotificationActivityEnabled = false;
  private Queue<SubscriptionAttributeTagRequest> requestAddAttributeQueue = new LinkedList<>();
  private boolean isProcessingAddAttributeQueue = false;
  private Queue<SubscriptionAttributeTagRequest> requestRemoveAttributeQueue = new LinkedList<>();
  private boolean isProcessingRemoveAttributeQueue = false;
  private Queue<SubscriptionAttributeTagRequest> requestAddTagQueue = new LinkedList<>();
  private boolean isProcessingAddTagQueue = false;
  private Queue<SubscriptionAttributeTagRequest> requestRemoveTagQueue = new LinkedList<>();
  private boolean isProcessingRemoveTagQueue = false;
  public Map<String, String> proccessedNotificationBannersMap = new HashMap<>();
  public boolean isTopicDialogHasToShow = false;
  public boolean isTopicDialogAPICalled = false;
  int appBannerPerDay;
  int appBannerPerSession;
  public static boolean notificationClickInProgress = false;
  public boolean appBannersNonBlocking = false;
  private final ExecutorService backgroundExecutor = newDaemonExecutor("CleverPushInit");
  private final ExecutorService databaseExecutor = newDaemonExecutor("CleverPushDatabase");
  private final Handler mainHandler = new Handler(Looper.getMainLooper());

  public CleverPush(@NonNull Context context) {
    if (context == null) {
      return;
    }

    if (context instanceof Application) {
      CleverPush.context = context;
    } else {
      CleverPush.context = context.getApplicationContext();
    }

    if (!isSessionStartCalled) {
      sessionListener = initSessionListener();
    }

    if ((Application) getContext() != null) {
      if (context instanceof Activity) {
        ActivityLifecycleListener.registerActivityLifecycleCallbacks((Application) getContext(), sessionListener,
            (Activity) context);
      } else {
        ActivityLifecycleListener.registerActivityLifecycleCallbacks((Application) getContext(), sessionListener);
      }
    }

    geofencingClient = LocationServices.getGeofencingClient(context);
  }

  /**
   * initialize CleverPush SDK
   */
  public void init() {
    init(null, null, null, null, true);
  }

  /**
   * initialize CleverPush SDK with notification received callback
   *
   * @param notificationReceivedListener callback for the notification received
   */
  public void init(@Nullable final NotificationReceivedListenerBase notificationReceivedListener) {
    String channelId = MetaDataUtils.getChannelId(CleverPush.context);
    init(channelId, notificationReceivedListener);
  }

  /**
   * initialize CleverPush SDK with notification opened callback
   *
   * @param notificationOpenedListener callback for the notification opened
   */
  public void init(@Nullable final NotificationOpenedListenerBase notificationOpenedListener) {
    String channelId = MetaDataUtils.getChannelId(CleverPush.context);
    init(channelId, notificationOpenedListener);
  }

  /**
   * initialize CleverPush SDK with subscribed callback
   *
   * @param subscribedListener callback for subscription
   */

  public void init(@Nullable final SubscribedListener subscribedListener) {
    String channelId = MetaDataUtils.getChannelId(CleverPush.context);
    init(channelId, subscribedListener);
  }

  /**
   * initialize CleverPush SDK for channel
   *
   * @param channelId channelID of the channel
   */
  public void init(String channelId) {
    init(channelId, null, null, null);
  }

  /**
   * initialize CleverPush SDK for channel with notification received callback
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   */
  public void init(String channelId, @Nullable final NotificationReceivedListenerBase notificationReceivedListener) {
    init(channelId, notificationReceivedListener, null, null);
  }

  /**
   * initialize CleverPush SDK for channel with notification opened callback
   *
   * @param channelId                  channelID of the channel
   * @param notificationOpenedListener callback for the notification opened
   */
  public void init(String channelId, @Nullable final NotificationOpenedListenerBase notificationOpenedListener) {
    init(channelId, null, notificationOpenedListener, null);
  }

  /**
   * initialize CleverPush SDK with notification opened callback and subscribed callback
   *
   * @param notificationOpenedListener callback for the notification opened
   * @param subscribedListener         callback for subscription
   */
  public void init(@Nullable final NotificationOpenedListenerBase notificationOpenedListener,
                   @Nullable final SubscribedListener subscribedListener) {
    init(null, null, notificationOpenedListener, subscribedListener);
  }

  /**
   * initialize CleverPush SDK with notification received callback and subscribed callback
   *
   * @param notificationReceivedListener callback for the notification received
   * @param subscribedListener           callback for subscription
   */
  public void init(@Nullable final NotificationReceivedListenerBase notificationReceivedListener,
                   @Nullable final SubscribedListener subscribedListener) {
    init(null, notificationReceivedListener, null, subscribedListener);
  }

  /**
   * initialize CleverPush SDK for channel with notification received callback and notification opened callback
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   * @param notificationOpenedListener   callback for the notification opened
   */
  public void init(String channelId, @Nullable final NotificationReceivedListenerBase notificationReceivedListener,
                   @Nullable final NotificationOpenedListenerBase notificationOpenedListener) {
    init(channelId, notificationReceivedListener, notificationOpenedListener, null);
  }

  /**
   * initialize CleverPush SDK for channel with subscribed callback
   *
   * @param channelId          channelID of the channel
   * @param subscribedListener callback for subscription
   */
  public void init(String channelId, @Nullable final SubscribedListener subscribedListener) {
    init(channelId, null, null, subscribedListener);
  }

  /**
   * initialize CleverPush SDK for channel with notification received callback and subscribed callback
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   * @param subscribedListener           callback for subscription
   */
  public void init(String channelId, @Nullable final NotificationReceivedListenerBase notificationReceivedListener,
                   @Nullable final SubscribedListener subscribedListener) {
    init(channelId, notificationReceivedListener, null, subscribedListener);
  }

  /**
   * initialize CleverPush SDK for channel with notification opened callback and subscribed callback
   *
   * @param channelId                  channelID of the channel
   * @param notificationOpenedListener callback for the notification opened
   * @param subscribedListener         callback for subscription
   */
  public void init(String channelId, @Nullable final NotificationOpenedListenerBase notificationOpenedListener,
                   @Nullable final SubscribedListener subscribedListener) {
    init(channelId, null, notificationOpenedListener, subscribedListener);
  }

  /**
   * initialize CleverPush SDK for channel with notification received, notification opened callback and subscribed callback
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   * @param notificationOpenedListener   callback for the notification opened
   * @param subscribedListener           callback for subscription
   */
  public void init(String channelId, @Nullable final NotificationReceivedListenerBase notificationReceivedListener,
                   @Nullable final NotificationOpenedListenerBase notificationOpenedListener,
                   @Nullable final SubscribedListener subscribedListener) {
    init(channelId, notificationReceivedListener, notificationOpenedListener, subscribedListener, true);
  }

  /**
   * initialize CleverPush SDK for channel with notification opened callback and subscribed callback and if there is autoRegister
   *
   * @param channelId                  channelID of the channel
   * @param notificationOpenedListener callback for the notification opened
   * @param subscribedListener         callback for subscription
   * @param autoRegister               boolean for auto register
   */
  public void init(String channelId, @Nullable final NotificationOpenedListenerBase notificationOpenedListener,
                   @Nullable final SubscribedListener subscribedListener, boolean autoRegister) {
    init(channelId, null, notificationOpenedListener, subscribedListener, autoRegister);
  }

  /**
   * initialize CleverPush SDK for channel with notification received callback and subscribed callback and if there is autoRegister
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   * @param subscribedListener           callback for subscription
   * @param autoRegister                 boolean for auto register
   */
  public void init(String channelId, @Nullable final NotificationReceivedListenerBase notificationReceivedListener,
                   @Nullable final SubscribedListener subscribedListener, boolean autoRegister) {
    init(channelId, notificationReceivedListener, null, subscribedListener, autoRegister);
  }

  /**
   * initialize CleverPush SDK for channel with notification received callback, notification opened and subscribed callback and if there is autoRegister
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   * @param notificationOpenedListener   callback for the notification opened
   * @param subscribedListener           callback for subscription
   * @param autoRegister                 boolean for auto register
   */
  public void init(String channelId, @Nullable final NotificationReceivedListenerBase notificationReceivedListener,
                   @Nullable final NotificationOpenedListenerBase notificationOpenedListener,
                   @Nullable final SubscribedListener subscribedListener, boolean autoRegister) {
    init(channelId, notificationReceivedListener, notificationOpenedListener, subscribedListener, autoRegister, null);
  }


  /**
   * initialize CleverPush SDK for channel with notification received callback, notification opened and subscribed callback and if there is autoRegister
   *
   * @param channelId                    channelID of the channel
   * @param notificationReceivedListener callback for the notification received
   * @param notificationOpenedListener   callback for the notification opened
   * @param subscribedListener           callback for subscription
   * @param autoRegister                 boolean for auto register
   * @param initializeListener           callback for the init
   */
  public void init(
          String channelId,
          @Nullable final NotificationReceivedListenerBase notificationReceivedListener,
          @Nullable final NotificationOpenedListenerBase notificationOpenedListener,
          @Nullable final SubscribedListener subscribedListener,
          boolean autoRegister,
          @Nullable final InitializeListener initializeListener) {

    this.channelId = channelId;
    channelConfig = null;
    initialized = false;

    if (isMainThread()) {
      backgroundExecutor.execute(() -> {
        prepareSharedPreferences();

        try {
          boolean posted = mainHandler.post(() -> {
            try {
              continueInit(
                      channelId,
                      notificationReceivedListener,
                      notificationOpenedListener,
                      subscribedListener,
                      autoRegister,
                      initializeListener);
            } catch (Exception exception) {
              Logger.e(LOG_TAG, "Error while continuing CleverPush init.", exception);
            }
          });

          if (!posted) {
            Logger.e(
                    LOG_TAG,
                    "Unable to continue CleverPush initialization on main thread.");
          }
        } catch (Exception exception) {
          Logger.e(
                  LOG_TAG,
                  "Error while continuing CleverPush init.",
                  exception);
        }
      });

      return;
    }

    prepareSharedPreferences();

    continueInit(
            channelId,
            notificationReceivedListener,
            notificationOpenedListener,
            subscribedListener,
            autoRegister,
            initializeListener);
  }

  /**
   * Loads CleverPush preferences and migrates the legacy file when channelId is missing.
   * Executed in the background to avoid blocking the main thread during initialization.
   */
  private void prepareSharedPreferences() {
    try {
      Context appContext = context;

      if (appContext == null) {
        return;
      }

      SharedPreferences sharedPreferences =
              SharedPreferencesManager.getSharedPreferences(appContext);

      if (sharedPreferences == null) {
        return;
      }

      if (!sharedPreferences.contains(CleverPushPreferences.CHANNEL_ID)) {
        SharedPreferencesManager.migrateSharedPreferences(appContext);
      }

    } catch (Exception exception) {
      Logger.e(
              LOG_TAG,
              "Error while preparing SharedPreferences in init.",
              exception);
    }
  }

  private void continueInit(@Nullable String channelId,
                            @Nullable NotificationReceivedListenerBase notificationReceivedListener,
                            @Nullable NotificationOpenedListenerBase notificationOpenedListener,
                            @Nullable SubscribedListener subscribedListener, boolean autoRegister,
                            @Nullable InitializeListener initializeListener) {
    this.channelId = channelId;

    if (context != null) {
      SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
      if (sharedPreferences != null) {
        setAppInstallationDate(sharedPreferences);
      }
    }

    if (notificationReceivedListener != null) {
      this.setNotificationReceivedListener(notificationReceivedListener);
    }
    if (notificationOpenedListener != null) {
      this.setNotificationOpenedListener(notificationOpenedListener);
    }
    if (subscribedListener != null) {
      this.setSubscribedListener(subscribedListener);
    }
    channelConfig = null;
    initialized = false;

    // try to get cached Channel ID from Shared Preferences
    if (this.channelId == null) {
      this.channelId = getChannelId(getContext());
    }

    if (getIabTcfMode() != null && getIabTcfMode() != IabTcfMode.DISABLED) {
      setTCF();
    }

    if (this.channelId != null) {
      Logger.d(LOG_TAG, "Initializing with Channel ID: " + this.channelId + " (SDK " + CleverPush.SDK_VERSION + ")");

      String storedChannelId = getChannelId(getContext());
      String storedSubscriptionId = getSubscriptionId(getContext());

      // Check if the channel id changed. Remove the Subscription ID in this case.
      // Maybe the user switched from Dev to Live environment.
      boolean isUnsubscribing = false;
      if (isChannelIdChanged(storedChannelId, storedSubscriptionId)) {
        try {
          if (subscriptionId != null && !subscriptionId.isEmpty()) {
            isUnsubscribing = true;
            this.unsubscribe(new UnsubscribedListener() {
              @Override
              public void onSuccess() {
                if (initializeListener != null) {
                  initializeListener.onInitialized();
                }
                fireInitializeListener();
              }

              @Override
              public void onFailure(Throwable throwable) {
                if (initializeListener != null) {
                  initializeListener.onInitialized();
                }
                fireInitializeListener();
              }
            });
          } else {
            Logger.d(LOG_TAG, "There is no subscription for CleverPush SDK.");
            this.clearSubscriptionData();
          }
        } catch (Throwable throwable) {
          Logger.e(LOG_TAG, "Error during unsubscribing in init.", throwable);
        }
      }
      addOrUpdateChannelId(getContext(), this.channelId);
      if (!isUnsubscribing) {
        if (initializeListener != null) {
          initializeListener.onInitialized();
        }
        fireInitializeListener();
      }
      // get channel config
      getChannelConfigFromChannelId(autoRegister, storedChannelId, storedSubscriptionId, initializeListener);
    } else {
      Logger.d(LOG_TAG,
          "No Channel ID specified (in AndroidManifest.xml or as firstParameter for init method), fetching config via Package Name: "
              + getContext().getPackageName());
      // get channel config
      getChannelConfigFromBundleId(
          "/channel-config?bundleId=" + getContext().getPackageName() + "&platformName=Android", autoRegister);
    }

    // increment app opens
    incrementAppOpens();

    setUpNotificationCategoryGroups();

    deleteDataBasedOnRetentionDays();
  }

  private static ExecutorService newDaemonExecutor(String threadName) {
    return Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, threadName);
      thread.setDaemon(true);
      return thread;
    });
  }

  private static boolean isMainThread() {
    try {
      Looper mainLooper = Looper.getMainLooper();
      return mainLooper != null && mainLooper == Looper.myLooper();
    } catch (RuntimeException exception) {
      return false;
    }
  }

  private void setAppInstallationDate(SharedPreferences sharedPreferences) {
    try {
      boolean containsAppInstallationDate = sharedPreferences.contains(CleverPushPreferences.APP_INSTALLATION_DATE);
      boolean containsSubscriptionCreatedAt = sharedPreferences.contains(CleverPushPreferences.SUBSCRIPTION_CREATED_AT);

      if (!containsAppInstallationDate) {
        String installationDate;

        if (containsSubscriptionCreatedAt) {
          long subscriptionCreatedAt = sharedPreferences.getLong(CleverPushPreferences.SUBSCRIPTION_CREATED_AT, 0);
          if (subscriptionCreatedAt == 0) {
            installationDate = new SimpleDateFormat(DATE_FORMAT_ISO, Locale.getDefault()).format(new Date());
          } else {
            long timestampInMillis = subscriptionCreatedAt * 1000L;

            Date date = new Date(timestampInMillis);
            SimpleDateFormat dateFormat = new SimpleDateFormat(DATE_FORMAT_ISO, Locale.getDefault());
            String subscriptionCreatedAtStr = dateFormat.format(date);

            installationDate = subscriptionCreatedAtStr.isEmpty()
                ? new SimpleDateFormat(DATE_FORMAT_ISO, Locale.getDefault()).format(new Date())
                : subscriptionCreatedAtStr;
          }
        } else {
          installationDate = new SimpleDateFormat(DATE_FORMAT_ISO, Locale.getDefault()).format(new Date());
        }

        sharedPreferences.edit()
            .putString(CleverPushPreferences.APP_INSTALLATION_DATE, installationDate)
            .apply();
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Failed to set APP_INSTALLATION_DATE in SharedPreferences: " + e.getLocalizedMessage(), e);
    }
  }

  public SessionListener initSessionListener() {
    return open -> {
      try {
        this.isAppOpen = open;
        if (open) {
          if (isSessionStartCalled) {
            return;
          }
          this.trackSessionStart();

          if (this.pendingRequestLocationPermissionCall) {
            this.requestLocationPermission();
          }

          if (this.pendingRequestNotificationPermissionCall && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            this.requestNotificationPermission(this.getCurrentActivity());
          }

          if (this.pendingInitFeaturesCall) {
            this.initFeatures();
          }

          if (this.appBannerModule != null && this.getCurrentActivity() != null) {
            String sessionChannelId = this.channelId;
            if (sessionChannelId == null || sessionChannelId.isEmpty()) {
              sessionChannelId = getSharedPreferences(getContext())
                      .getString(CleverPushPreferences.CHANNEL_ID, null);
            }
            this.appBannerModule.initSession(sessionChannelId);
          } else if (this.getCurrentActivity() == null) {
            Logger.e(LOG_TAG, "getCurrentActivity() is null");
          }

          if (this.pendingPageViews.size() > 0) {
            for (PageView pageView : this.pendingPageViews) {
              this.trackPageView(pageView.getUrl(), pageView.getParams());
            }
            this.pendingPageViews = new ArrayList<>();
          }

          if (isAutoResubscribe()
                  && (getSubscriptionId(CleverPush.context) == null || getSubscriptionId(CleverPush.context).isEmpty())
                  && areNotificationsEnabled()) {
            Logger.d(LOG_TAG, "autoResubscribe");
            subscribe();
          }
        } else {
          isSessionStartCalled = false;
          this.trackSessionEnd();
        }
      } catch (Exception e) {
        Logger.e(LOG_TAG, "Error in initSessionListener.", e);
      }
    };
  }

  public void setNotificationReceivedListener(
      @Nullable final NotificationReceivedListenerBase notificationReceivedListener) {
    this.notificationReceivedListener = notificationReceivedListener;
  }

  public void setNotificationOpenedListener(@Nullable final NotificationOpenedListenerBase notificationOpenedListener) {
    this.notificationOpenedListener = notificationOpenedListener;

    if (notificationOpenedListener instanceof NotificationOpenedCallbackListener
        && !notificationOpenShouldStartActivity()) {
      Logger.d(LOG_TAG,
          "The NotificationOpenedCallbackListener is supposed to be used with the notification_open_activity_disabled meta data option, which is not being used at the moment.");
    }

    // fire listeners for unprocessed open notifications
    if (this.notificationOpenedListener != null) {
      for (NotificationOpenedResult result : getUnprocessedOpenedNotifications()) {
        fireNotificationOpenedListener(result);
        result.setNotificationOpenedActivity(null); // Make sure we have no garbage collection problems
      }
      unprocessedOpenedNotifications.clear();
    }
  }

  public void setSubscribedListener(@Nullable final SubscribedListener subscribedListener) {
    this.subscribedListener = subscribedListener;
  }

  public void getChannelConfigFromChannelId(boolean autoRegister, String storedChannelId, String storedSubscriptionId, InitializeListener listener) {
    if (this.channelId == null || this.channelId.isEmpty()) {
      Logger.w(LOG_TAG, "getChannelConfigFromChannelId: Channel ID is null or empty.");
      return;
    }

    CleverPush instance = this;
    String configPath = "/channel/" + this.channelId + "/config";
    if (developmentMode) {
      configPath += "?t=" + System.currentTimeMillis();
    }
    CleverPushHttpClient.getWithRetry(configPath,
        new ChannelConfigFromChannelIdResponseHandler(instance, listener).getResponseHandler(autoRegister, storedChannelId,
            storedSubscriptionId));
  }

  public void getChannelConfigFromBundleId(String url, boolean autoRegister) {
    CleverPush instance = this;
    CleverPushHttpClient.getWithRetry(url,
        new ChannelConfigFromBundleIdResponseHandler(instance, initializeListener).getResponseHandler(autoRegister));
  }

  public void incrementAppOpens() {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    SharedPreferences.Editor editor = sharedPreferences.edit();
    int appOpens = sharedPreferences.getInt(CleverPushPreferences.APP_OPENS, 0) + 1;
    editor.putInt(CleverPushPreferences.APP_OPENS, appOpens);
    editor.apply();
  }

  /**
   * Returns true after the channel-config response has been stored.
   * This is still false when {@code init} returns, including before preference loading moved off the main thread.
   */
  public boolean isInitialized() {
    return this.channelId != null && this.channelConfig != null;
  }

  /**
   * subscribe or sync subscription
   *
   * @param autoRegister boolean for auto register
   */
  public void subscribeOrSync(boolean autoRegister) {
    subscribeOrSync(autoRegister, false);
  }

  public void subscribeOrSync(boolean autoRegister, boolean isChannelIdChanged) {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    sharedPreferences.edit().putString(CleverPushPreferences.CHANNEL_ID, getChannelId(getContext())).apply();

    String subscriptionId = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_ID, null);

    if (subscriptionId != null && !this.areNotificationsEnabled()
            && !this.ignoreDisabledNotificationPermission) {
      Logger.d(LOG_TAG, "notification authorization revoked, unsubscribing");
      this.unsubscribe(new UnsubscribedListener() {
        @Override
        public void onSuccess() {
          initFeatures();
        }

        @Override
        public void onFailure(Throwable throwable) {
          initFeatures();
        }
      });
    } else if (shouldAutoSubscribe(sharedPreferences, autoRegister, subscriptionId)) {
      boolean newSubscription = subscriptionId == null;
      this.subscribe(newSubscription, new SubscribedCallbackListener() {
        @Override
        public void onSuccess(String subscriptionId) {
          initFeatures();
        }

        @Override
        public void onFailure(Throwable exception) {
          initFeatures();
        }
      });
    } else {
      if (subscriptionId != null) {
        Date nextSyncDate = new Date(getNextSync(sharedPreferences) * MILLISECONDS_PER_SECOND);
        SimpleDateFormat dateFormat = new SimpleDateFormat(DATE_FORMAT_ISO, Locale.getDefault());
        String formattedDate = dateFormat.format(nextSyncDate);
        Logger.d(LOG_TAG, "Subscribed with ID (next sync at " + formattedDate + "): " + subscriptionId);

        this.getSubscriptionManager().checkChangedPushToken(channelConfig);
      }
      this.fireSubscribedListener(subscriptionId);
      this.setSubscriptionId(subscriptionId);
      initFeatures(isChannelIdChanged);
    }
  }

  private int getNextSync(SharedPreferences sharedPreferences) {
    int lastSync = sharedPreferences.getInt(CleverPushPreferences.SUBSCRIPTION_LAST_SYNC, 0);
    return lastSync + SYNC_SUBSCRIPTION_INTERVAL;
  }

  private boolean shouldAutoSubscribe(SharedPreferences sharedPreferences, boolean autoRegister,
                                      String subscriptionId) {
    int nextSync = getNextSync(sharedPreferences);
    boolean isUnsubscribed = sharedPreferences.getBoolean(CleverPushPreferences.UNSUBSCRIBED, false);
    return (!isUnsubscribed && subscriptionId == null && autoRegister)
            || isSyncTimePassed(nextSync, subscriptionId)
            || isAppVersionChanged(sharedPreferences, subscriptionId);
  }

  private boolean isSyncTimePassed(int nextSync, String subscriptionId) {
    int currentTime = (int) (System.currentTimeMillis() / MILLISECONDS_PER_SECOND);
    return subscriptionId != null && nextSync < currentTime;
  }

  boolean isAppVersionChanged(SharedPreferences sharedPreferences, String subscriptionId) {
    if (subscriptionId == null || subscriptionId.isEmpty()) {
      return false;
    }
    String currentAppVersion = getCurrentAppVersion();
    if (currentAppVersion == null || currentAppVersion.isEmpty()) {
      return false;
    }
    String storedAppVersion = sharedPreferences.getString(
            CleverPushPreferences.SUBSCRIPTION_APP_VERSION, null);
    boolean changed = storedAppVersion == null || storedAppVersion.isEmpty()
            || !storedAppVersion.equals(currentAppVersion);
    return changed;
  }

  String getCurrentAppVersion() {
    try {
      Context appContext = getContext();
      if (appContext == null) {
        return "";
      }
      PackageInfo packageInfo = appContext.getPackageManager()
              .getPackageInfo(appContext.getPackageName(), 0);
      return packageInfo.versionName != null ? packageInfo.versionName : "";
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error fetching current app version.", e);
      return "";
    }
  }

  /**
   * initialize the features
   */
  public void initFeatures() {
    initFeatures(false);
  }

  public void initFeatures(boolean isChannelIdChanged) {
    try {
      if (getCurrentActivity() == null) {
        this.pendingInitFeaturesCall = true;
        return;
      }

      Logger.d(LOG_TAG, "initFeatures");

      this.pendingInitFeaturesCall = false;

      if (this.isSubscribed()) {
        this.showTopicDialogOnNewAdded();
      }
      this.initAppReview();
      this.initGeoFences();

      appBannerModule = getAppBannerModule();

      if (pendingAppBannerTrackingEnabled != null) {
        appBannerModule.setTrackingEnabled(pendingAppBannerTrackingEnabled);
        pendingAppBannerTrackingEnabled = null;
      }

      if (getPendingAppBannerEvents() != null) {
        for (TriggeredEvent event : getPendingAppBannerEvents()) {
          appBannerModule.triggerEvent(event);
        }
        pendingAppBannerEvents = null;
      }

      if (getPendingShowAppBannerId() != null) {
        appBannerModule.showBanner(pendingShowAppBannerId, pendingShowAppBannerNotificationId);
        pendingShowAppBannerId = null;
        pendingShowAppBannerNotificationId = null;
      }

      appBannerModule.initSession(channelId, isChannelIdChanged);

      BroadcastReceiverUtils.registerReceiver(this);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in initFeatures.", e);
    }
  }

  /**
   * initialize the App review
   */
  void initAppReview() {
    this.getChannelConfig(config -> {
      if (config != null && config.optBoolean("appReviewEnabled")) {
        try {
          SharedPreferences sharedPreferences = getSharedPreferences(getContext());

          if (sharedPreferences.getLong(CleverPushPreferences.APP_REVIEW_SHOWN, 0) == 0) {
            int appReviewSeconds = config.optInt("appReviewSeconds", 0);
            int appReviewOpens = config.optInt("appReviewOpens", 0);
            int appReviewDays = config.optInt("appReviewDays", 0);

            long currentUnixTime = System.currentTimeMillis() / MILLISECONDS_PER_SECOND;
            long allowedUnixTime =
                sharedPreferences.getLong(CleverPushPreferences.SUBSCRIPTION_CREATED_AT, 0) + (appReviewDays
                    * SECONDS_PER_DAY);
            int appOpens = sharedPreferences.getInt(CleverPushPreferences.APP_OPENS, 1);

            if (currentUnixTime >= allowedUnixTime && appOpens >= appReviewOpens) {
              (getCurrentActivity()).runOnUiThread(() -> {
                getHandler().postDelayed(() -> {
                  if (getSharedPreferences(getContext()).getLong(CleverPushPreferences.APP_REVIEW_SHOWN, 0) == 0) {
                    SharedPreferences.Editor editor = sharedPreferences.edit();
                    editor.putLong(CleverPushPreferences.APP_REVIEW_SHOWN,
                        System.currentTimeMillis() / MILLISECONDS_PER_SECOND);
                    editor.apply();

                    showFiveStarsDialog(config);
                  }
                }, appReviewSeconds * MILLISECONDS_PER_SECOND);
              });
            }
          }
        } catch (Exception ex) {
          Logger.d(LOG_TAG, "Error in initAppReview.", ex);
        }
      }
    });
  }

  void showFiveStarsDialog(JSONObject config) {
    try {
      FiveStarsDialog dialog = new FiveStarsDialog(
              getCurrentActivity(),
              config.optString("appReviewEmail")
      );
      dialog.setRateText(config.optString("appReviewText"))
              .setTitle(config.optString("appReviewTitle"))
              .setPositiveButtonText(config.optString("appReviewYes"))
              .setNegativeButtonText(config.optString("appReviewLater"))
              .setNeverButtonText(config.optString("appReviewNo"))
              .setForceMode(false)
              .show();
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in displaying FiveStarsDialog.", e);
    }
  }

  private void requestPermission(Activity dialogActivity, String permissionType,
                                 PermissionActivity.PermissionCallback callback) {
    try {
      if (dialogActivity == null || dialogActivity.getClass().equals(PermissionActivity.class)) {
        return;
      }

      Logger.d(LOG_TAG, "Requesting permission: " + permissionType);

      PermissionActivity.registerAsCallback(permissionType, callback);

      Intent intent = new Intent(dialogActivity, PermissionActivity.class);
      intent.setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
      intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
      intent.putExtra(PermissionActivity.INTENT_EXTRA_PERMISSION_TYPE, permissionType);
      dialogActivity.startActivity(intent);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Exception during permission request.", e);
    }
  }

  public void requestLocationPermission() {
    this.requestLocationPermission(getCurrentActivity());
  }

  public void requestLocationPermission(Activity dialogActivity) {
    if (this.hasLocationPermission()) {
      return;
    }
    if (dialogActivity == null) {
      this.pendingRequestLocationPermissionCall = true;
      return;
    }
    this.pendingRequestLocationPermissionCall = false;
    this.requestPermission(dialogActivity, Manifest.permission.ACCESS_FINE_LOCATION,
        new PermissionActivity.PermissionCallback() {
          @Override
          public void onGrant() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              BackgroundLocationPermissionDialog.show(dialogActivity);
            } else {
              if (geofenceList == null || geofenceList.size() == 0) {
                initGeoFences();
              }
            }
          }

          @Override
          public void onDeny() {

          }
        });
  }

  /**
   * request for push notification
   */
  @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
  public void requestNotificationPermission(Activity dialogActivity) {

    if (this.hasNotificationPermission()) {
      return;
    }
    if (dialogActivity == null) {
      this.pendingRequestNotificationPermissionCall = true;
      return;
    }
    this.pendingRequestNotificationPermissionCall = false;
    CleverPush self = this;
    this.requestPermission(dialogActivity, Manifest.permission.POST_NOTIFICATIONS,
        new PermissionActivity.PermissionCallback() {
          @Override
          public void onGrant() {
            if (!ignoreDisabledNotificationPermission) {
              subscribe(true, pendingSubscribeCallbackListener);
            }
          }

          @Override
          public void onDeny() {
            if (!ignoreDisabledNotificationPermission) {
              String error =
                  "Can not subscribe because the notification permission has been denied by the user. You can call CleverPush.setIgnoreDisabledNotificationPermission(true) to still allow subscriptions, e.g. for silent pushes.";
              Logger.d(LOG_TAG, error);
              if (pendingSubscribeCallbackListener != null) {
                pendingSubscribeCallbackListener.onFailure(new Exception(error));
              }

              self.setConfirmAlertShown();
            }
          }
        });
  }

  /**
   * to check if app has location permission
   */
  public boolean hasLocationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      return ContextCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION)
          == PackageManager.PERMISSION_GRANTED &&
          ContextCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_BACKGROUND_LOCATION)
              == PackageManager.PERMISSION_GRANTED;
    } else {
      return ContextCompat.checkSelfPermission(getContext(), Manifest.permission.ACCESS_FINE_LOCATION)
          == PackageManager.PERMISSION_GRANTED;
    }
  }

  /**
   * to check if app has notification permission
   */
  @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
  public boolean hasNotificationPermission() {
    return ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS)
        == PackageManager.PERMISSION_GRANTED;
  }

  private void savePreferencesMap(String mapKey, Map<String, Integer> inputMap) {
    Logger.d(LOG_TAG, "savePreferencesMap: " + mapKey + " - " + inputMap.toString());
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    JSONObject jsonObject = new JSONObject(inputMap);
    String jsonString = jsonObject.toString();
    SharedPreferences.Editor editor = sharedPreferences.edit();
    editor.remove(mapKey).apply();
    editor.putString(mapKey, jsonString).apply();
  }

  private Map<String, Integer> loadPreferencesMap(String mapKey) {
    Map<String, Integer> outputMap = new HashMap<>();
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    try {
      String jsonString = sharedPreferences.getString(mapKey, (new JSONObject()).toString());
      JSONObject jsonObject = new JSONObject(jsonString);
      Iterator<String> keysItr = jsonObject.keys();
      while (keysItr.hasNext()) {
        String key = keysItr.next();
        Integer value = jsonObject.getInt(key);
        outputMap.put(key, value);
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while parsing JSON in loadPreferencesMap.", e);
    }
    Logger.d(LOG_TAG, "loadPreferencesMap: " + mapKey + " - " + outputMap.toString());
    return outputMap;
  }

  void checkTags(String urlStr, Map<String, ?> params) {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);

    try {
      URL url = new URL(urlStr);
      String pathname = url.getPath();
      Logger.d(LOG_TAG, "checkTags: " + pathname);

      this.getAvailableTags(tags -> {
        if (tags != null) {
          CleverPush self = this;
          for (ChannelTag tag : tags) {
            TagsMatcher.autoAssignTagMatches(getCurrentActivity(), tag, pathname, params, matches -> {
              if (matches) {
                Logger.d(LOG_TAG, "checkTag: matches: YES - " + tag.getName());

                String visitsStorageKey = "cleverpush-tag-autoAssignVisits-" + tag.getId();
                String sessionsStorageKey = "cleverpush-tag-autoAssignSessions-" + tag.getId();

                int visitsNeeded = Math.max(tag.getAutoAssignVisits(), 0);

                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                String dateKey = dateFormat.format(Calendar.getInstance().getTime());
                Date dateAfter = null;
                if (tag.getAutoAssignDays() > 0) {
                  dateAfter = new Date();
                  dateAfter.setDate(dateAfter.getDate() - tag.autoAssignDays);
                }

                int visits = 0;
                Map<String, Integer> dailyVisits = new HashMap<>();
                if (tag.getAutoAssignDays() > 0 && dateAfter != null) {
                  try {
                    dailyVisits = self.loadPreferencesMap(visitsStorageKey);

                    for (Map.Entry<String, Integer> entry : dailyVisits.entrySet()) {
                      String curDateKey = entry.getKey();
                      Integer value = entry.getValue();
                      Date curDate = dateFormat.parse(curDateKey);
                      if (curDate.equals(dateAfter) || curDate.after(dateAfter)) {
                        visits += value;
                      } else {
                        dailyVisits.remove(curDateKey);
                      }
                    }
                  } catch (Exception err) {
                    dailyVisits = new HashMap<>();
                  }
                } else {
                  visits = sharedPreferences.getInt(visitsStorageKey, 0);
                }

                int sessionsNeeded = Math.max(tag.getAutoAssignSessions(), 0);
                int sessions = 0;

                Map<String, Integer> dailySessions = new HashMap<>();
                if (tag.getAutoAssignDays() > 0 && dateAfter != null) {
                  try {
                    dailySessions = self.loadPreferencesMap(sessionsStorageKey);

                    for (Map.Entry<String, Integer> entry : dailySessions.entrySet()) {
                      String curDateKey = entry.getKey();
                      Integer value = entry.getValue();
                      Date curDate = dateFormat.parse(curDateKey);
                      if (curDate.equals(dateAfter) || curDate.after(dateAfter)) {
                        sessions += value;
                      } else {
                        dailySessions.remove(curDateKey);
                      }
                    }
                  } catch (Exception err) {
                    dailySessions = new HashMap<>();
                  }
                } else {
                  sessions = sharedPreferences.getInt(sessionsStorageKey, 0);
                }

                if (sessions >= sessionsNeeded) {
                  if (visits >= visitsNeeded) {
                    if (tag.getAutoAssignSeconds() > 0) {
                      new Timer().schedule(new TimerTask() {
                        @Override
                        public void run() {
                          if (self.currentPageUrl.equals(urlStr)) {
                            self.addSubscriptionTag(tag.getId());
                          }
                        }
                      }, tag.getAutoAssignSeconds() * MILLISECONDS_PER_SECOND);
                    } else {
                      self.addSubscriptionTag(tag.getId());
                    }
                  } else {
                    if (tag.getAutoAssignDays() > 0) {
                      int dateVisits = 0;
                      Integer currVisits = dailyVisits.get(dateKey);
                      if (currVisits != null) {
                        dateVisits = currVisits;
                      }
                      dateVisits += 1;
                      dailyVisits.put(dateKey, dateVisits);

                      self.savePreferencesMap(visitsStorageKey, dailyVisits);
                    } else {
                      visits += 1;
                      SharedPreferences.Editor editor = sharedPreferences.edit();
                      editor.remove(visitsStorageKey).apply();
                      editor.putInt(visitsStorageKey, visits).apply();
                    }
                  }
                } else {
                  if (tag.getAutoAssignDays() > 0) {
                    int dateVisits = 0;
                    Integer currVisits = dailyVisits.get(dateKey);
                    if (currVisits != null) {
                      dateVisits = currVisits;
                    }
                    dateVisits += 1;
                    dailyVisits.put(dateKey, dateVisits);

                    self.savePreferencesMap(visitsStorageKey, dailyVisits);

                    if (!autoAssignSessionsCounted.containsKey(tag.getId())) {
                      int dateSessions = 0;
                      Integer currSessions = dailySessions.get(dateKey);
                      if (currSessions != null) {
                        dateSessions = currSessions;
                      }
                      dateSessions += 1;
                      dailySessions.put(dateKey, dateSessions);

                      autoAssignSessionsCounted.put(tag.getId(), true);
                      self.savePreferencesMap(sessionsStorageKey, dailySessions);
                    }
                  } else {
                    visits += 1;
                    SharedPreferences.Editor editor = sharedPreferences.edit();
                    editor.remove(visitsStorageKey).apply();
                    editor.putInt(visitsStorageKey, visits).apply();

                    if (!autoAssignSessionsCounted.containsKey(tag.getId())) {
                      sessions += 1;
                      editor.remove(sessionsStorageKey).apply();
                      editor.putInt(sessionsStorageKey, sessions).apply();

                      autoAssignSessionsCounted.put(tag.getId(), true);
                    }
                  }
                }
              } else {
                Logger.d(LOG_TAG, "checkTag: matches: NO - " + tag.getName());
              }
            });
          }
        }
      });
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in checkTags.", e);
    }
  }

  /**
   * initialize Geo Fences
   */
  public void initGeoFences() {
    if (hasLocationPermission()) {
      googleApiClient = getGoogleApiClient();
      getChannelConfig(config -> {
        if (config != null) {
          try {
            JSONArray geoFenceArray = config.getJSONArray("geoFences");
            if (geoFenceArray != null) {
              for (int i = 0; i < geoFenceArray.length(); i++) {
                JSONObject geoFence = geoFenceArray.getJSONObject(i);
                if (geoFence != null) {
                  geofenceList.add(new Geofence.Builder()
                      .setRequestId(geoFence.getString("_id"))
                      .setCircularRegion(
                          geoFence.getDouble("latitude"),
                          geoFence.getDouble("longitude"),
                          geoFence.getLong("radius"))
                      .setExpirationDuration(Geofence.NEVER_EXPIRE) // Future: use "endsAt" instead
                      .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER | Geofence.GEOFENCE_TRANSITION_EXIT)
                      .build());
                }
              }
            }
          } catch (Exception ex) {
            Logger.d(LOG_TAG, "Error in initGeoFences.", ex);
          }
        }
      });

      if (geofenceList.size() > 0) {
        googleApiClient.connect();
      }
    }
  }

  GoogleApiClient getGoogleApiClient() {
    return new GoogleApiClient.Builder(CleverPush.context)
        .addConnectionCallbacks(getConnectionCallbacks())
        .addOnConnectionFailedListener(getOnConnectionFailedListener())
        .addApi(LocationServices.API)
        .build();
  }

  private GoogleApiClient.OnConnectionFailedListener getOnConnectionFailedListener() {
    return connectionResult -> Logger.d(LOG_TAG, "GoogleApiClient onConnectionFailed");
  }

  private GeofencingRequest getGeofencingRequest() {
    GeofencingRequest.Builder builder = new GeofencingRequest.Builder();
    builder.setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER);
    builder.addGeofences(geofenceList);
    return builder.build();
  }

  private PendingIntent getGeofencePendingIntent() {
    if (geofencePendingIntent != null) {
      return geofencePendingIntent;
    }
    Intent intent = new Intent(CleverPush.context, GeofenceBroadcastReceiver.class);
    geofencePendingIntent = PendingIntent.getBroadcast(CleverPush.context, 0, intent,
        PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    return geofencePendingIntent;
  }

  private GoogleApiClient.ConnectionCallbacks getConnectionCallbacks() {
    return new GoogleApiClient.ConnectionCallbacks() {
      @Override
      @SuppressWarnings({"MissingPermission"})
      public void onConnected(@Nullable Bundle bundle) {
        try {
          Logger.d(LOG_TAG, "GoogleApiClient onConnected");

          if (getCurrentActivity() != null) {
            if (geofenceList.size() > 0) {
              geofencingClient.addGeofences(getGeofencingRequest(), getGeofencePendingIntent())
                      .addOnSuccessListener(getCurrentActivity(), new OnSuccessListener<Void>() {
                        @Override
                        public void onSuccess(Void aVoid) {
                          Logger.i(LOG_TAG, "GoogleApiClient onConnected success");
                        }
                      })
                      .addOnFailureListener(getCurrentActivity(), new OnFailureListener() {
                        @Override
                        public void onFailure(@NonNull Exception e) {
                          Logger.e(LOG_TAG, "GoogleApiClient onConnected failure. " + e.getLocalizedMessage(), e);
                        }
                      });
            }
          } else {
            Logger.e(LOG_TAG, "getConnectionCallbacks onConnected getCurrentActivity() is null");
          }
        } catch (Exception e) {
          Logger.e(LOG_TAG, "Error in getConnectionCallbacks onConnected", e);
        }
      }

      @Override
      public void onConnectionSuspended(int i) {
        Logger.d(LOG_TAG, "GoogleApiClient onConnectionSuspended");
      }
    };
  }

  public void onBeaconDetected(BeaconDetectedListener listener) {
    this.pendingBeaconDetectedListener = listener;
    try {
      BeaconManager.getInstance(getContext()).setBeaconDetectedListener(listener);
    } catch (Throwable t) {
      Logger.e(LOG_TAG, "Error setting beacon detected listener.", t);
    }
  }

  /**
   * Enables debug beacon scanning to log all BLE advertisements.
   * For diagnostics only; disable in production. Call before {@link #initBeacons()}.
   */
  public void setBeaconDebugScanAll(boolean enabled) {
    try {
      BeaconManager.getInstance(getContext()).setDebugScanAllBeacons(enabled);
    } catch (Throwable t) {
      Logger.e(LOG_TAG, "Error setting beacon debug scan mode.", t);
    }
  }

  /**
   * Optional: sets how many minutes to wait before the same beacon
   * can trigger again in the same app session.
   *
   * @param intervalMinutes wait time in minutes (0 = every detection)
   */
  public void setBeaconEventInterval(long intervalMinutes) {
    try {
      long intervalMs = intervalMinutes <= 0 ? 0L : intervalMinutes * 60_000L;
      BeaconManager.getInstance(getContext()).setCooldownMs(intervalMs);
    } catch (Throwable t) {
      Logger.e(LOG_TAG, "Error setting beacon event interval.", t);
    }
  }

  /**
   * Starts beacon monitoring and automatically handles
   * setup, permissions, and scanning configuration.
   */
  public void initBeacons() {
    initBeacons(getCurrentActivity());
  }

  public void initBeacons(Activity dialogActivity) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
      Logger.w(LOG_TAG, "initBeacons: BLE scanning requires Android 5.0 (API 21) or higher.");
      return;
    }

    BeaconManager beaconManager = BeaconManager.getInstance(getContext());
    if (this.pendingBeaconDetectedListener != null) {
      beaconManager.setBeaconDetectedListener(this.pendingBeaconDetectedListener);
    }

    if (!beaconManager.isBleSupported()) {
      Logger.w(LOG_TAG, "initBeacons: This device does not support Bluetooth Low Energy.");
      return;
    }

    if (hasBeaconPermissions()) {
      startBeaconMonitoring();
      return;
    }

    if (!ActivityLifecycleListener.isValidHostActivity(dialogActivity)) {
      if (beaconInitDeferred) {
        return;
      }
      beaconInitDeferred = true;
      Logger.d(LOG_TAG, "initBeacons: no usable host activity yet, deferring until an Activity is resumed.");
      getActivityLifecycleListener().setActivityInitializedListener(() -> {
        beaconInitDeferred = false;
        initBeacons(getCurrentActivity());
      });
      return;
    }

    requestBeaconPermissions(dialogActivity);
  }

  private void startBeaconMonitoring() {
    getChannelConfig(config -> {
      try {
        List<BeaconConfig> beacons = BeaconConfig.listFromConfig(config);
        if (beacons.isEmpty()) {
          Logger.d(LOG_TAG, "initBeacons: no beacons configured for this channel.");
          return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          BeaconManager.getInstance(getContext()).start(beacons);
        }
      } catch (Throwable t) {
        Logger.e(LOG_TAG, "Error starting beacon monitoring.", t);
      }
    });
  }

  public String[] getRequiredBeaconPermissions() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      // ACCESS_FINE_LOCATION is required in addition to the Bluetooth permissions: beacon
      // advertisements are on Android's BLE location denylist and are only delivered to scanners
      // that hold location permission (we do not use neverForLocation).
      return new String[] {
          "android.permission.BLUETOOTH_SCAN",
          "android.permission.BLUETOOTH_CONNECT",
          Manifest.permission.ACCESS_FINE_LOCATION
      };
    }
    return new String[] {Manifest.permission.ACCESS_FINE_LOCATION};
  }

  public boolean hasBeaconPermissions() {
    for (String permission : getRequiredBeaconPermissions()) {
      if (ContextCompat.checkSelfPermission(getContext(), permission) != PackageManager.PERMISSION_GRANTED) {
        return false;
      }
    }
    return true;
  }

  private void requestBeaconPermissions(Activity dialogActivity) {
    String[] missing = getMissingBeaconPermissions();
    if (missing.length == 0) {
      startBeaconMonitoring();
      return;
    }
    requestPermissions(dialogActivity, missing, new PermissionActivity.PermissionCallback() {
      @Override
      public void onGrant() {
        Logger.d(LOG_TAG, "initBeacons: beacon permissions granted.");
        startBeaconMonitoring();
      }

      @Override
      public void onDeny() {
        Logger.d(LOG_TAG, "initBeacons: beacon permissions denied by user. Monitoring not started. "
            + "Call initBeacons() again to retry (e.g. after explaining why it is needed).");
      }
    });
  }

  private String[] getMissingBeaconPermissions() {
    List<String> missing = new ArrayList<>();
    for (String permission : getRequiredBeaconPermissions()) {
      if (ContextCompat.checkSelfPermission(getContext(), permission) != PackageManager.PERMISSION_GRANTED) {
        missing.add(permission);
      }
    }
    return missing.toArray(new String[0]);
  }

  private void requestPermissions(Activity dialogActivity, String[] permissionTypes,
                                  PermissionActivity.PermissionCallback callback) {
    try {
      if (dialogActivity == null || dialogActivity.getClass().equals(PermissionActivity.class)) {
        return;
      }
      if (permissionTypes == null || permissionTypes.length == 0) {
        return;
      }

      Logger.d(LOG_TAG, "Requesting permissions: " + Arrays.toString(permissionTypes));

      PermissionActivity.registerAsCallback(PermissionActivity.keyFor(permissionTypes), callback);

      Intent intent = new Intent(dialogActivity, PermissionActivity.class);
      intent.setFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
      intent.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
      intent.putExtra(PermissionActivity.INTENT_EXTRA_PERMISSION_TYPES, permissionTypes);
      dialogActivity.startActivity(intent);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Exception during multi-permission request.", e);
    }
  }

  public void trackPageView(String url) {
    this.trackPageView(url, null);
  }

  public void trackPageView(String url, Map<String, ?> params) {
    try {
      if (getCurrentActivity() == null) {
        this.pendingPageViews.add(new PageView(url, params));
        return;
      }

      this.currentPageUrl = url;

      this.checkTags(url, params);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in trackPageView.", e);
    }
  }

  public void autoTrackWebViewPages(String url) {
    trackPageView(url);
  }

  public void setWebViewClientListener(WebView webView, WebViewClientListener webViewClientListener,
                                       Map<String, ?> params) {
    this.webViewClientListener = webViewClientListener;
    webView.setWebViewClient(new CleverPushWebViewClient(params, webViewClientListener, this));
  }

  void trackSessionStart() {
    Logger.d(LOG_TAG, "trackSessionStart");
    this.sessionVisits = 0;
    this.sessionStartedTimestamp = System.currentTimeMillis() / MILLISECONDS_PER_SECOND;
    this.waitForTrackingConsent(() -> this.getChannelConfig(config -> {
      if (config != null && config.optBoolean("trackAppStatistics") || getSubscriptionId(getContext()) != null) {
        updateServerSessionStart();
      }
    }));
  }

  public void updateServerSessionStart() {
    if (isSessionStartCalled) {
      return;
    }
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "updateServerSessionStart"))
      return;

    isSessionStartCalled = true;
    CleverPush instance = this;
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    String fcmToken = sharedPreferences.getString(CleverPushPreferences.FCM_TOKEN, null);
    String lastNotificationId = sharedPreferences.getString(CleverPushPreferences.LAST_NOTIFICATION_ID, null);

    JSONObject jsonBody = new JSONObject();
    try {
      jsonBody.put("channelId", channelId);
      jsonBody.put("subscriptionId", getSubscriptionId(getContext()));
      jsonBody.put("fcmToken", fcmToken);
      jsonBody.put("lastNotificationId", lastNotificationId);
    } catch (JSONException ex) {
      Logger.e(LOG_TAG, "Error creating updateServerSessionStart request parameter", ex);
    }

    CleverPushHttpClient.postWithRetry("/subscription/session/start", jsonBody,
        new TrackSessionStartResponseHandler(instance).getResponseHandler());
  }

  public void increaseSessionVisits() {
    this.sessionVisits += 1;
  }

  void trackSessionEnd() {
    Logger.d(LOG_TAG, "trackSessionEnd");
    if (getSessionStartedTimestamp() == 0) {
      Logger.e(LOG_TAG, "Error tracking session end - session started timestamp is 0");
      return;
    }

    this.waitForTrackingConsent(() -> this.getChannelConfig(config -> {
      if (config != null && config.optBoolean("trackAppStatistics") || getSubscriptionId(getContext()) != null) {
        updateServerSessionEnd();
      }

      this.sessionStartedTimestamp = 0;
      this.sessionVisits = 0;
    }));
  }

  public void updateServerSessionEnd() {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "updateServerSessionEnd"))
      return;

    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    String fcmToken = sharedPreferences.getString(CleverPushPreferences.FCM_TOKEN, null);
    long sessionEndedTimestamp = System.currentTimeMillis() / MILLISECONDS_PER_SECOND;
    long sessionDuration = sessionEndedTimestamp - getSessionStartedTimestamp();

    JSONObject jsonBody = new JSONObject();
    try {
      jsonBody.put("channelId", channelId);
      jsonBody.put("subscriptionId", getSubscriptionId(getContext()));
      jsonBody.put("fcmToken", fcmToken);
      jsonBody.put("visits", getSessionVisits());
      jsonBody.put("duration", sessionDuration);
    } catch (JSONException ex) {
      Logger.e(LOG_TAG, "Error creating updateServerSessionEnd request parameter", ex);
    }

    CleverPushHttpClient.postWithRetry("/subscription/session/end", jsonBody, new CleverPushHttpClient.ResponseHandler() {
      @Override
      public void onSuccess(String response) {
        Logger.d(LOG_TAG, "Session ended");
      }

      @Override
      public void onFailure(int statusCode, String response, Throwable throwable) {
        if (throwable != null) {
          Logger.e(LOG_TAG, "Failed to end session." +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response +
                  "\nError: " + throwable.getMessage()
          );
        } else {
          Logger.e(LOG_TAG, "Failed to end session." +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response
          );
        }
      }
    });
  }

  public boolean isSubscribed() {
    return getSharedPreferences(getContext()).contains(CleverPushPreferences.SUBSCRIPTION_ID);
  }

  public void subscribe() {
    subscribe(false);
  }

  private void subscribe(boolean newSubscription) {
    subscribe(newSubscription, null, getCurrentActivity());
  }

  public void subscribe(SubscribedCallbackListener subscribedCallbackListener) {
    subscribe(false, subscribedCallbackListener, getCurrentActivity());
  }

  public void subscribe(SubscribedCallbackListener subscribedCallbackListener, Activity dialogActivity) {
    subscribe(false, subscribedCallbackListener, dialogActivity);
  }

  private void subscribe(boolean newSubscription, SubscribedCallbackListener subscribedCallbackListener) {
    subscribe(newSubscription, subscribedCallbackListener, getCurrentActivity());
  }

  private void subscribe(boolean newSubscription, SubscribedCallbackListener subscribedCallbackListener,
                         Activity dialogActivity) {
    if (getIabTcfMode() != null && getIabTcfMode() == IabTcfMode.SUBSCRIBE_WAIT_FOR_CONSENT) {
      this.waitForSubscribeConsent(() -> {
        handleSubscribe(newSubscription, subscribedCallbackListener, dialogActivity);
      });
    } else {
      handleSubscribe(newSubscription, subscribedCallbackListener, dialogActivity);
    }
  }

  private void handleSubscribe(boolean newSubscription, SubscribedCallbackListener subscribedCallbackListener,
                               Activity dialogActivity) {
    try {
      if (isSubscriptionInProgress()) {
        if (subscribedCallbackListener != null) {
          subscribedCallbackListener.onFailure(new Exception("Subscription is already in progress"));
        }
        return;
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !this.hasNotificationPermission() && shouldAutoRequestNotificationPermission()) {
        if (!this.ignoreDisabledNotificationPermission) {
          this.pendingSubscribeCallbackListener = subscribedCallbackListener;
        }

        this.requestNotificationPermission(dialogActivity);

        if (!this.ignoreDisabledNotificationPermission) {
          return;
        }
      }

      if (!this.areNotificationsEnabled() && !this.ignoreDisabledNotificationPermission) {
        String error =
                "Can not subscribe because notifications have been disabled by the user. You can call CleverPush.setIgnoreDisabledNotificationPermission(true) to still allow subscriptions, e.g. for silent pushes.";
        Logger.d(LOG_TAG, error);

        if (subscribedCallbackListener != null) {
          subscribedCallbackListener.onFailure(new Exception(error));
        }
        return;
      }

      this.subscriptionInProgress = true;
      SharedPreferences.Editor editor = getSharedPreferences(getContext()).edit();
      editor.putBoolean(CleverPushPreferences.UNSUBSCRIBED, false);
      editor.apply();

      this.getChannelConfig(config -> {
        SubscriptionManager subscriptionManager = this.getSubscriptionManager();
        CleverPush self = this;
        subscriptionManager.subscribe(config, new SubscribedCallbackListener() {
          @Override
          public void onSuccess(String newSubscriptionId) {
            self.subscriptionInProgress = false;
            Logger.d(LOG_TAG, "subscribed with ID: " + newSubscriptionId);

            self.setSubscriptionId(newSubscriptionId);

            if (!isSessionStartCalled) {
              self.trackSessionStart();
            }

            if (!isSubscribeForTopicsDialog) {
              if (newSubscriptionId != null && isSubscriptionChanged()) {
                if (config != null && !config.optBoolean("confirmAlertHideChannelTopics", false)) {
                  JSONArray channelTopics = config.optJSONArray("channelTopics");
                  if (channelTopics != null && channelTopics.length() > 0) {
                    Set<String> topics = self.getSubscriptionTopics();
                    if (topics == null || topics.size() == 0) {
                      self.setSubscriptionTopics(setUpSelectedTopicIds(channelTopics).toArray(new String[0]));
                    }
                    isTopicDialogHasToShow = true;
                    updatePendingTopicsDialog(true);
                  }
                }
              }
            }

            if (!isTopicDialogHasToShow) {
              self.fireSubscribedListener(newSubscriptionId);
            }

            if (isSubscriptionChanged() && !isConfirmAlertShown()) {
              // If the confirm alert has not been tracked by the customer already,
              // we will track it here retroperspectively to ensure opt-in rate statistics
              // are correct
              self.setConfirmAlertShown();
            }

            if (subscribedCallbackListener != null) {
              subscribedCallbackListener.onSuccess(newSubscriptionId);
            }
          }

          @Override
          public void onFailure(Throwable exception) {
            self.subscriptionInProgress = false;

            if (subscribedCallbackListener != null) {
              subscribedCallbackListener.onFailure(exception);
            }
          }
        });
      });
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in handleSubscribe.", e);
      this.subscriptionInProgress = false;
      if (subscribedCallbackListener != null) {
        subscribedCallbackListener.onFailure(e);
      }
    }
  }

  public void updatePendingTopicsDialog(Boolean pendingTopicsDialog) {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    SharedPreferences.Editor editor = sharedPreferences.edit();
    editor.putBoolean(CleverPushPreferences.PENDING_TOPICS_DIALOG, pendingTopicsDialog);
    editor.apply();
    updateTopicLastCheckedTime();
    CleverPush.instance.showPendingTopicsDialog();
  }

  private Set<String> setUpSelectedTopicIds(JSONArray channelTopics) {
    Set<String> selectedTopicIds = new HashSet<>();
    for (int i = 0; i < channelTopics.length(); i++) {
      JSONObject channelTopic = channelTopics.optJSONObject(i);
      if (channelTopic != null) {
        boolean defaultUnchecked = channelTopic.optBoolean("defaultUnchecked", false);
        if (!defaultUnchecked) {
          String id = channelTopic.optString("_id", "");
          if (!id.isEmpty()) {
            selectedTopicIds.add(id);
          }
        }
      }
    }
    return selectedTopicIds;
  }

  public void unsubscribe() {
    this.unsubscribe(null);
  }

  public void unsubscribe(UnsubscribedListener listener) {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "unsubscribe"))
      return;

    String subscriptionId = getSubscriptionId(getContext());
    if (subscriptionId != null && !subscriptionId.isEmpty()) {
      JSONObject jsonBody = getJsonObject();
      try {
        jsonBody.put("channelId", channelId);
        jsonBody.put("subscriptionId", subscriptionId);
      } catch (JSONException e) {
        Logger.e(LOG_TAG, "Error creating unsubscribe request parameter", e);
      }

      CleverPushHttpClient.postWithRetry("/subscription/unsubscribe", jsonBody,
              new UnsubscribeResponseHandler(this, listener).getResponseHandler());
    } else {
      Logger.d(LOG_TAG, "unsubscribe: There is no subscription for CleverPush SDK.");
      if (listener != null) {
        listener.onFailure( new Exception("There is no subscription for CleverPush SDK."));
      }
      clearSubscriptionData();
    }
  }

  JSONObject getJsonObject() {
    return new JSONObject();
  }

  JSONObject getJsonObject(String jsonString) {
    try {
      return new JSONObject(jsonString);
    } catch (JSONException exception) {
      Logger.d(LOG_TAG, "Error while creating JSONObject from string", exception);
    }
    return null;
  }

  public void setTrackingConsentRequired(Boolean required) {
    trackingConsentRequired = required;
  }

  public void waitForTrackingConsent(TrackingConsentListener listener) {
    if (listener != null) {
      if (isTrackingConsentRequired() && !hasTrackingConsent()) {
        if (!hasTrackingConsentCalled() || (hasTrackingConsentCalled() && !hasTrackingConsent())) {
          getTrackingConsentListeners().add(listener);
        }
      } else {
        listener.ready();
      }
    }
  }

  public void setTrackingConsent(Boolean consent) {
    boolean previousTrackingConsent = hasTrackingConsent;
    hasTrackingConsentCalled = true;
    hasTrackingConsent = consent;

    if (!hasTrackingConsent && previousTrackingConsent) {
      // hasTrackingConsent was true before, so call the removal method
      removeSubscriptionTagsAndAttributes();
      stopCampaigns(null);
    }

    if (hasTrackingConsent) {
      Collection<TrackingConsentListener> copyTrackingConsentListeners = new ArrayList<>(trackingConsentListeners);
      for (TrackingConsentListener listener : copyTrackingConsentListeners) {
        listener.ready();
      }
    }

    if (getIabTcfMode() != null && getIabTcfMode() != IabTcfMode.DISABLED && !previousTrackingConsent && hasTrackingConsent) {
      trackingConsentListeners = new ArrayList<>();
    }

    if (isTrackingConsentRequired() && !hasTrackingConsent && trackingConsentListeners.size() > 0) {
      return;
    }

    trackingConsentListeners = new ArrayList<>();
  }

  public void stopCampaigns(StopCampaignListener listener) {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "stopCampaigns"))
      return;

    String subscriptionId = getSubscriptionId(getContext());
    if (subscriptionId != null && !subscriptionId.isEmpty()) {
      JSONObject jsonBody = getJsonObject();
      try {
        jsonBody.put("channelId", channelId);
        jsonBody.put("subscriptionId", subscriptionId);
      } catch (JSONException e) {
        Logger.e(LOG_TAG, "Error creating stopCampaigns request parameter", e);
      }

      CleverPushHttpClient.postWithRetry("/subscription/stop-campaigns", jsonBody,
              new StopCampaignResponseHandler(this, listener).getResponseHandler());
    } else {
      Logger.d(LOG_TAG, "stopCampaigns: There is no subscription for CleverPush SDK.");
      if (listener != null) {
        listener.onFailure( new Exception("There is no subscription for CleverPush SDK."));
      }
    }
  }

  private void removeSubscriptionTagsAndAttributes() {
    try {
      if (getSubscriptionId(CleverPush.context) == null || getSubscriptionId(CleverPush.context).isEmpty()) {
        Logger.d(LOG_TAG, "removeSubscriptionTagsAndAttributes: There is no subscription for CleverPush SDK.");
        return;
      }
      Set<String> subscribedTagIds = this.getSubscriptionTags();
      Map<String, Object> subscriptionAttributes = this.getSubscriptionAttributes();

      if (subscribedTagIds != null && subscribedTagIds.size() > 0) {
        String[] tagIdsArray = subscribedTagIds.toArray(new String[0]);
        removeSubscriptionTagTrackingImplementation(null, tagIdsArray);
      }

      if (subscriptionAttributes != null && subscriptionAttributes.size() > 0) {
        for (Map.Entry<String, Object> entry : subscriptionAttributes.entrySet()) {
          String key = entry.getKey();
          Object value = entry.getValue();

          if (value instanceof String) {
            this.setSubscriptionAttributeObjectImplementation(key, "", new SetSubscriptionAttributeResponseHandler());
          } else {
            this.setSubscriptionAttributeObjectImplementation(key, new String[0], new SetSubscriptionAttributeResponseHandler());
          }
        }
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error at removeSubscriptionTagsAndAttributes.", e);
    }
  }

  public void setSubscribeConsentRequired(Boolean required) {
    subscribeConsentRequired = required;
  }

  public void waitForSubscribeConsent(SubscribeConsentListener listener) {
    if (listener != null) {
      if (isSubscribeConsentRequired() && !hasSubscribeConsent()) {
        if (!hasSubscribeConsentCalled() || (hasSubscribeConsentCalled() && !hasSubscribeConsent())) {
          getSubscribeConsentListeners().add(listener);
        }
      } else {
        listener.ready();
      }
    }
  }

  public void setSubscribeConsent(Boolean consent) {
    boolean previousSubscribeConsent = hasSubscribeConsent;
    hasSubscribeConsentCalled = true;
    hasSubscribeConsent = consent;

    if (hasSubscribeConsent) {
      Collection<SubscribeConsentListener> copySubscribeConsentListeners = new ArrayList<>(subscribeConsentListeners);
      for (SubscribeConsentListener listener : copySubscribeConsentListeners) {
        listener.ready();
      }
    }

    if (getIabTcfMode() != null && getIabTcfMode() != IabTcfMode.DISABLED && !previousSubscribeConsent && hasSubscribeConsent) {
      subscribeConsentListeners = new ArrayList<>();
    }

    if (isSubscribeConsentRequired() && !hasSubscribeConsent && subscribeConsentListeners.size() > 0) {
      return;
    }

    subscribeConsentListeners = new ArrayList<>();
  }

  /**
   * @deprecated use this method with ChannelConfigListener
   */
  @Deprecated
  public synchronized JSONObject getChannelConfig() {
    while (channelConfig == null) {
      try {
        wait();
      } catch (InterruptedException e) {
      }
    }
    notifyAll();
    return channelConfig;
  }

  public synchronized static void getChannelConfig(ChannelConfigListener listener) {
    if (listener != null) {
      if (channelConfig == null && !initialized) {
        getChannelConfigListeners.add(listener);
      } else {
        listener.ready(channelConfig);
      }
    }
  }

  public synchronized void setChannelConfig(JSONObject value) {
    channelConfig = value;
    notifyAll();

    if (channelConfig != null || initialized) {
      for (ChannelConfigListener listener : getChannelConfigListeners) {
        listener.ready(channelConfig);
      }
      getChannelConfigListeners = new ArrayList<>();
    }
  }

  /**
   * @deprecated use this method with SubscribedListener
   */
  @Deprecated
  public synchronized String getSubscriptionId() {
    while (subscriptionId == null) {
      try {
        wait();
      } catch (InterruptedException e) {
      }
    }
    notifyAll();
    return subscriptionId;
  }

  public synchronized void getSubscriptionId(SubscribedListener listener) {
    if (listener == null) {
      return;
    }

    boolean hasSubscription = subscriptionId != null && !subscriptionId.isEmpty();
    if (hasSubscription) {
      listener.subscribed(subscriptionId);
      return;
    }

    boolean shouldWaitForSubscription = !initialized || isSubscriptionInProgress() || isSubscribed();
    Logger.d(LOG_TAG, "getSubscriptionId: There is no subscription for CleverPush SDK.");
    if (shouldWaitForSubscription) {
      getSubscriptionIdListeners.add(listener);
    } else {
      listener.subscribed(null);
    }
  }

  public void getDeviceToken(DeviceTokenListener listener) {
    if (listener != null) {
      SharedPreferences sharedPreferences = getSharedPreferences(getContext());
      String fcmToken = sharedPreferences.getString(CleverPushPreferences.FCM_TOKEN, null);
      listener.complete(fcmToken);
    }
  }

  public synchronized void setSubscriptionId(String value) {
    subscriptionId = value;
    notifyAll();

    if (subscriptionId == null || subscriptionId.isEmpty()) {
      Logger.d(LOG_TAG, "setSubscriptionId: There is no subscription for CleverPush SDK.");
    }

    for (SubscribedListener listener : getSubscriptionIdListeners) {
      if (listener == null) {
        continue;
      }
      listener.subscribed(subscriptionId);
    }
    getSubscriptionIdListeners = new ArrayList<>();
  }

  public boolean isNotificationReceivedListenerCallback() {
    return notificationReceivedListener != null
        && notificationReceivedListener instanceof NotificationReceivedCallbackListener;
  }

  public boolean isUsingNotificationOpenedCallbackListener() {
    return notificationOpenedListener != null
        && notificationOpenedListener instanceof NotificationOpenedCallbackListener;
  }

  public boolean fireNotificationReceivedListener(final NotificationOpenedResult openedResult) {
    if (notificationReceivedListener == null) {
      return false;
    }
    notificationReceivedListener.notificationReceived(openedResult);
    return true;
  }

  public boolean fireNotificationOpenedListener(final NotificationOpenedResult openedResult) {
    if (openedResult.getNotification().getAppBanner() != null) {
      getActivityLifecycleListener().setActivityInitializedListener(new ActivityInitializedListener() {
        @Override
        public void initialized() {
          String notificationId = openedResult.getNotification().getId();
          String appBanner = openedResult.getNotification().getAppBanner();

          if (!proccessedNotificationBannersMap.containsKey(notificationId) ||
                  !proccessedNotificationBannersMap.containsValue(appBanner)) {
            showAppBanner(appBanner, notificationId);
            proccessedNotificationBannersMap.put(notificationId, appBanner);
          }
        }
      });
    }

    if (notificationOpenedListener == null) {
      unprocessedOpenedNotifications.add(openedResult);
      return false;
    }

    if (notificationOpenedListener instanceof NotificationOpenedCallbackListener) {
      ((NotificationOpenedCallbackListener) notificationOpenedListener).notificationOpenedCallback(openedResult,
          openedResult.getNotificationOpenedActivity());
    } else {
      notificationOpenedListener.notificationOpened(openedResult);
    }

    return true;
  }

  public boolean fireNotificationReceivedCallbackListener(final NotificationOpenedResult openedResult) {
    if (notificationReceivedListener == null
        || !(notificationReceivedListener instanceof NotificationReceivedCallbackListener)) {
      return false;
    }
    return ((NotificationReceivedCallbackListener) notificationReceivedListener).notificationReceivedCallback(
        openedResult);
  }

  public void removeNotificationReceivedListener() {
    notificationReceivedListener = null;
  }

  public void removeNotificationOpenedListener() {
    notificationOpenedListener = null;
  }

  public void fireSubscribedListener(final String subscriptionId) {
    if (getSubscribedListener() == null || subscriptionId == null) {
      return;
    }
    getSubscribedListener().subscribed(subscriptionId);
  }

  public void removeSubscribedListener() {
    subscribedListener = null;
  }

  private SubscriptionManager subscriptionManager;

  public SubscriptionManager getSubscriptionManager() {
    if (subscriptionManager != null) {
      return subscriptionManager;
    }
    if (supportsADM()) {
      subscriptionManager = new SubscriptionManagerADM(CleverPush.context);
    } else if ((hasFCMLibrary() || hasGCMLibrary()) && isGMSInstalledAndEnabled()) {
      subscriptionManager = new SubscriptionManagerFCM(CleverPush.context);
    } else if (supportsHMS()) {
      subscriptionManager = new SubscriptionManagerHMS(CleverPush.context);
    } else {
      subscriptionManager = new SubscriptionManagerFCM(CleverPush.context);
    }

    return subscriptionManager;
  }

  public void setSubscriptionManager(SubscriptionManager subscriptionManager) {
    this.subscriptionManager = subscriptionManager;
  }

  static boolean hasFCMLibrary() {
    try {
      Class.forName("com.google.firebase.messaging.FirebaseMessaging");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  private static boolean hasGCMLibrary() {
    try {
      Class.forName("com.google.android.gms.gcm.GoogleCloudMessaging");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  static boolean isGMSInstalledAndEnabled() {
    try {
      PackageManager pm = CleverPush.context.getPackageManager();
      PackageInfo info =
          pm.getPackageInfo(GoogleApiAvailability.GOOGLE_PLAY_SERVICES_PACKAGE, PackageManager.GET_META_DATA);
      return info.applicationInfo.enabled;
    } catch (PackageManager.NameNotFoundException e) {
      return false;
    }
  }

  private static boolean hasHMSAvailabilityLibrary() {
    try {
      Class.forName("com.huawei.hms.api.HuaweiApiAvailability");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  private static boolean hasHMSPushKitLibrary() {
    try {
      Class.forName("com.huawei.hms.aaid.HmsInstanceId");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  private static boolean hasHMSAGConnectLibrary() {
    try {
      Class.forName("com.huawei.agconnect.config.AGConnectServicesConfig");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  static boolean hasAllHMSLibrariesForPushKit() {
    return hasHMSAGConnectLibrary() && hasHMSPushKitLibrary();
  }

  private static boolean isHMSCoreInstalledAndEnabled() {
    HuaweiApiAvailability availability = HuaweiApiAvailability.getInstance();
    return availability.isHuaweiMobileServicesAvailable(CleverPush.context) == 0;
  }

  private boolean supportsADM() {
    try {
      Class.forName("com.amazon.device.messaging.ADM");
      return true;
    } catch (ClassNotFoundException e) {
      return false;
    }
  }

  private boolean supportsHMS() {
    if (!hasHMSAvailabilityLibrary() || !hasAllHMSLibrariesForPushKit()) {
      return false;
    }
    return isHMSCoreInstalledAndEnabled();
  }

  public Set<String> getSubscriptionTags() {
    return getSharedPreferences(getContext()).getStringSet(CleverPushPreferences.SUBSCRIPTION_TAGS, new HashSet<>());
  }

  public Set<String> getSubscriptionTopics() {
    return getSharedPreferences(getContext()).getStringSet(CleverPushPreferences.SUBSCRIPTION_TOPICS, new HashSet<>());
  }

  public boolean hasSubscriptionTopic(String topicId) {
    return this.getSubscriptionTopics().contains(topicId);
  }

  public boolean hasSubscriptionTopics() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    return sharedPreferences.contains(CleverPushPreferences.SUBSCRIPTION_TOPICS);
  }

  public boolean hasDeSelectAll() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    return sharedPreferences.getBoolean(CleverPushPreferences.SUBSCRIPTION_TOPICS_DESELECT_ALL, false);
  }

  public void setDeSelectAll(Boolean deSelectAll) {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    SharedPreferences.Editor editor = sharedPreferences.edit();
    editor.putBoolean(CleverPushPreferences.SUBSCRIPTION_TOPICS_DESELECT_ALL, deSelectAll);
    editor.apply();
  }

  public Map<String, Object> getSubscriptionAttributes() {
    Map<String, Object> outputMap = new HashMap<>();
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    try {
      if (sharedPreferences != null) {
        String jsonString =
            sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES, (new JSONObject()).toString());
        JSONObject jsonObject = getJsonObject(jsonString);
        Iterator<String> keysItr = jsonObject.keys();
        while (keysItr.hasNext()) {
          String k = keysItr.next();
          Object v = jsonObject.get(k);
          outputMap.put(k, v);
        }
      }
    } catch (Exception ex) {
      Logger.e(LOG_TAG, "Error while getting subscription attribute.", ex);
    }
    return outputMap;
  }

  public boolean hasSubscriptionTag(String tagId) {
    return this.getSubscriptionTags().contains(tagId);
  }

  public Object getSubscriptionAttribute(String attributeId) {
    return this.getSubscriptionAttributes().get(attributeId);
  }

  public Set<ChannelTag> getAvailableTagsFromConfig(JSONObject channelConfig) {
    Set<ChannelTag> tags = new HashSet<>();
    if (channelConfig != null && channelConfig.has("channelTags")) {
      Gson gson = new Gson();
      try {
        JSONArray tagsArray = channelConfig.getJSONArray("channelTags");
        if (tagsArray != null) {
          for (int i = 0; i < tagsArray.length(); i++) {
            JSONObject tagObject = tagsArray.getJSONObject(i);
            if (tagObject != null) {
              ChannelTag tag = gson.fromJson(tagObject.toString(), ChannelTag.class);
              tags.add(tag);
            }
          }
        }
      } catch (JSONException ex) {
        Logger.d(LOG_TAG, "Error while getting available tags from channel config.", ex);
      }
    }
    return tags;
  }

  @Deprecated
  public Set<ChannelTag> getAvailableTags() {
    JSONObject channelConfig = this.getChannelConfig();
    return this.getAvailableTagsFromConfig(channelConfig);
  }

  public void getAvailableTags(ChannelTagsListener listener) {
    this.getChannelConfig(channelConfig -> {
      listener.ready(this.getAvailableTagsFromConfig(channelConfig));
    });
  }

  Set<CustomAttribute> getAvailableAttributesFromConfig(JSONObject channelConfig) {
    Set<CustomAttribute> attributes = new HashSet<>();
    if (channelConfig != null && channelConfig.has("customAttributes")) {
      try {
        JSONArray attributesArray = channelConfig.getJSONArray("customAttributes");
        if (attributesArray != null) {
          for (int i = 0; i < attributesArray.length(); i++) {
            JSONObject attributeObject = attributesArray.getJSONObject(i);
            if (attributeObject != null) {
              CustomAttribute attribute =
                  new CustomAttribute(attributeObject.getString("id"), attributeObject.getString("name"));
              attributes.add(attribute);
            }
          }
        }
      } catch (JSONException ex) {
        Logger.d(LOG_TAG,  "Error while getting available attributes from channel config.", ex);
      }
    }
    return attributes;
  }

  /**
   * @deprecated use this method with ChannelAttributesListener
   */
  @Deprecated
  public Set<CustomAttribute> getAvailableAttributes() {
    JSONObject channelConfig = this.getChannelConfig();
    return this.getAvailableAttributesFromConfig(channelConfig);
  }

  public void getAvailableAttributes(ChannelAttributesListener listener) {
    this.getChannelConfig(channelConfig -> {
      listener.ready(this.getAvailableAttributesFromConfig(channelConfig));
    });
  }

  public void getAvailableTopics(ChannelTopicsListener listener) {
    this.getChannelConfig(channelConfig -> {
      listener.ready(this.getAvailableTopicsFromConfig(channelConfig));
    });
  }

  private Set<ChannelTopic> getAvailableTopicsFromConfig(JSONObject channelConfig) {
    Set<ChannelTopic> topics = new LinkedHashSet<>();
    if (channelConfig != null && channelConfig.has("channelTopics")) {
      try {
        JSONArray topicsArray = channelConfig.getJSONArray("channelTopics");
        if (topicsArray != null) {
          for (int i = 0; i < topicsArray.length(); i++) {
            JSONObject topicObject = topicsArray.getJSONObject(i);
            if (topicObject != null) {
              Map<String, String> customData = null;
              try {
                JSONObject customDataObject = topicObject.optJSONObject("customData");
                if (customDataObject != null) {
                  customData = new Gson().fromJson(customDataObject.toString(), HashMap.class);
                }
              } catch (Exception e) {
                Logger.e(LOG_TAG, "Error parsing customData for topic.", e);
              }

              Map<String, String> nameTranslationMap = ChannelTopic.parseNameTranslation(topicObject);

              ChannelTopic topic = new ChannelTopic(
                      topicObject.getString("_id"),
                      topicObject.optString("name"),
                      topicObject.optString("parentTopic", null),
                      topicObject.optBoolean("defaultUnchecked", false),
                      topicObject.optString("fcmBroadcastTopic", null),
                      topicObject.optString("externalId", null),
                      customData,
                      topicObject.optBoolean("nameTranslationEnabled", false),
                      nameTranslationMap,
                      ChannelTopic.parseDescription(topicObject));
              topics.add(topic);
            }
          }
        }
      } catch (JSONException ex) {
        Logger.e(LOG_TAG, "Error while getting available topics from channel config.", ex);
      }
    }
    return topics;
  }

  public void addSubscriptionTopic(String topicId) {
    addSubscriptionTopic(topicId, (CompletionListener) null);
  }

  public void addSubscriptionTopic(String topicId, CompletionListener completionListener) {
    addSubscriptionTopic(topicId, new CompletionFailureListener() {
      @Override
      public void onComplete() {
        if (completionListener != null) {
          completionListener.onComplete();
        }
      }

      @Override
      public void onFailure(Exception exception) {

      }
    });
  }

  public void addSubscriptionTopic(String topicId, CompletionFailureListener completionListener) {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "addSubscriptionTopic")) {
      notifyCompletionFailure(completionListener, "Channel ID is null or empty.");
      return;
    }

    this.getSubscriptionId(subscriptionId -> {
      if (subscriptionId == null || subscriptionId.isEmpty()) {
        Logger.d(LOG_TAG, "addSubscriptionTopic: There is no subscription for CleverPush SDK.");
        notifyNoSubscriptionFailure(completionListener);
        return;
      }
      Set<String> topics = new HashSet<>(this.getSubscriptionTopics());
      if (topics.contains(topicId)) {
        if (completionListener != null) {
          completionListener.onComplete();
        }
        return;
      }
      topics.add(topicId);
      List<String> list = new ArrayList<>(topics);
      String[] topicsArray = list.toArray(new String[0]);
      this.setSubscriptionTopics(topicsArray);

      JSONObject jsonBody = new JSONObject();
      try {
        jsonBody.put("channelId", channelId);
        jsonBody.put("topicId", topicId);
        jsonBody.put("subscriptionId", subscriptionId);
      } catch (JSONException ex) {
        Logger.e(LOG_TAG, "Error creating addSubscriptionTopic request parameter", ex);
      }
      CleverPushHttpClient.ResponseHandler responseHandler =
          new SetSubscriptionTopicsResponseHandler(this).getResponseHandler(topicsArray, completionListener, false);
      CleverPushHttpClient.postWithRetry(
          "/subscription/topic/add",
          jsonBody,
          responseHandler);
    });
  }

  public void removeSubscriptionTopic(String topicId) {
    removeSubscriptionTopic(topicId, (CompletionListener) null);
  }

  public void removeSubscriptionTopic(String topicId, CompletionListener listener) {
    removeSubscriptionTopic(topicId, new CompletionFailureListener() {
      @Override
      public void onComplete() {
        if (listener != null) {
          listener.onComplete();
        }
      }

      @Override
      public void onFailure(Exception exception) {

      }
    });
  }

  public void removeSubscriptionTopic(String topicId, CompletionFailureListener completionListener) {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "removeSubscriptionTopic")) {
      notifyCompletionFailure(completionListener, "Channel ID is null or empty.");
      return;
    }

    this.getSubscriptionId(subscriptionId -> {
      if (subscriptionId == null || subscriptionId.isEmpty()) {
        Logger.d(LOG_TAG, "removeSubscriptionTopic: There is no subscription for CleverPush SDK.");
        notifyNoSubscriptionFailure(completionListener);
        return;
      }
      Set<String> topics = new HashSet<>(this.getSubscriptionTopics());
      if (!topics.contains(topicId)) {
        if (completionListener != null) {
          completionListener.onComplete();
        }
        return;
      }
      topics.remove(topicId);
      List<String> list = new ArrayList<>(topics);
      String[] topicsArray = list.toArray(new String[0]);
      this.setSubscriptionTopics(topicsArray);

      JSONObject jsonBody = new JSONObject();
      try {
        jsonBody.put("channelId", channelId);
        jsonBody.put("topicId", topicId);
        jsonBody.put("subscriptionId", subscriptionId);
      } catch (JSONException ex) {
        Logger.e(LOG_TAG, "Error creating removeSubscriptionTopic request parameter", ex);
      }
      CleverPushHttpClient.ResponseHandler responseHandler =
          new SetSubscriptionTopicsResponseHandler(this).getResponseHandler(topicsArray, completionListener, false);
      CleverPushHttpClient.postWithRetry("/subscription/topic/remove",
          jsonBody,
          responseHandler);
    });
  }

  private synchronized void processAddTagQueue() {
    if (requestAddTagQueue.isEmpty()) {
      isProcessingAddTagQueue = false;
      return;
    }

    isProcessingAddTagQueue = true;
    SubscriptionAttributeTagRequest request = requestAddTagQueue.poll();

    if (request != null) {
      if (request.getTagId() != null) {
        addSubscriptionTagTrackingConsent(new CompletionFailureListener() {
          @Override
          public void onComplete() {
            processAddTagQueue();
          }

          @Override
          public void onFailure(Exception exception) {
            processAddTagQueue();
          }
        }, request.getTagId());
      } else if (request.getTagIds() != null) {
        addSubscriptionTagTrackingConsent(new CompletionFailureListener() {
          @Override
          public void onComplete() {
            processAddTagQueue();
          }

          @Override
          public void onFailure(Exception exception) {
            processAddTagQueue();
          }
        }, request.getTagIds());
      }
    }
  }

  public synchronized void addSubscriptionTags(String[] tagIds) {
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forTags(tagIds);
    requestAddTagQueue.add(req);
    if (!isProcessingAddTagQueue) {
      processAddTagQueue();
    }
  }

  public synchronized void addSubscriptionTag(String tagId) {
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forTag(tagId);
    requestAddTagQueue.add(req);
    if (!isProcessingAddTagQueue) {
      processAddTagQueue();
    }
  }

  public void addSubscriptionTag(String tagId, CompletionFailureListener listener) {
    addSubscriptionTagTrackingConsent(listener, tagId);
  }

  private void addSubscriptionTagTrackingConsent(CompletionFailureListener listener, String... tagIds) {
    startTrackingConsent(getAddSubscriptionTagsSubscribedListener(listener, tagIds));
  }

  private SubscribedListener getAddSubscriptionTagsSubscribedListener(CompletionFailureListener completionListener,
                                                                      String... tagIds) {
    return subscriptionId -> {
      if (addSubscriptionTagsHelper != null && !addSubscriptionTagsHelper.isFinished()) {
        addSubscriptionTagsHelper.addTagIds(tagIds);
        return;
      }
      addSubscriptionTagsHelper =
          new AddSubscriptionTags(subscriptionId, this.channelId, getSharedPreferences(getContext()),
              completionListener, tagIds);
      addSubscriptionTagsHelper.addSubscriptionTags();
    };
  }

  private synchronized void processRemoveTagQueue() {
    if (requestRemoveTagQueue.isEmpty()) {
      isProcessingRemoveTagQueue = false;
      return;
    }

    isProcessingRemoveTagQueue = true;
    SubscriptionAttributeTagRequest request = requestRemoveTagQueue.poll();

    if (request != null) {
      if (request.getTagId() != null) {
        removeSubscriptionTagTrackingConsent(new CompletionFailureListener() {
          @Override
          public void onComplete() {
            processRemoveTagQueue();
          }

          @Override
          public void onFailure(Exception exception) {
            processRemoveTagQueue();
          }
        }, request.getTagId());
      } else if (request.getTagIds() != null) {
        removeSubscriptionTagTrackingConsent(new CompletionFailureListener() {
          @Override
          public void onComplete() {
            processRemoveTagQueue();
          }

          @Override
          public void onFailure(Exception exception) {
            processRemoveTagQueue();
          }
        }, request.getTagIds());
      }
    }
  }

  public void removeSubscriptionTags(String[] tagIds) {
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forTags(tagIds);
    requestRemoveTagQueue.add(req);

    if (!isProcessingRemoveTagQueue) {
      processRemoveTagQueue();
    }
  }

  public void removeSubscriptionTag(String tagId) {
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forTag(tagId);
    requestRemoveTagQueue.add(req);

    if (!isProcessingRemoveTagQueue) {
      processRemoveTagQueue();
    }
  }

  public void removeSubscriptionTag(String tagId, CompletionFailureListener listener) {
    removeSubscriptionTagTrackingConsent(listener, tagId);
  }

  private void removeSubscriptionTagTrackingConsent(CompletionFailureListener listener, String... tagIds) {
    startTrackingConsent(getRemoveSubscriptionTagSubscribedListener(listener, tagIds));
  }

  private SubscribedListener getRemoveSubscriptionTagSubscribedListener(CompletionFailureListener listener,
                                                                        String... tagIds) {
    return subscriptionId -> {
      if (removeSubscriptionTagsHelper != null && !removeSubscriptionTagsHelper.isFinished()) {
        removeSubscriptionTagsHelper.addTagIds(tagIds);
        return;
      }
      removeSubscriptionTagsHelper =
          new RemoveSubscriptionTags(subscriptionId, this.channelId, getSharedPreferences(getContext()), listener,
              tagIds);
      removeSubscriptionTagsHelper.removeSubscriptionTags();
    };
  }

  private void startTrackingConsent(SubscribedListener subscribedListener) {
    this.waitForTrackingConsent(() -> new Thread(() -> this.getSubscriptionId(subscribedListener)).start());
  }

  private void removeSubscriptionTagTrackingImplementation(CompletionFailureListener listener,
                                                           String... tagIds) {
    this.getSubscriptionId(subscriptionId -> {
      if (subscriptionId != null && !subscriptionId.isEmpty()) {
        if (removeSubscriptionTagsHelper != null && !removeSubscriptionTagsHelper.isFinished()) {
          removeSubscriptionTagsHelper.addTagIds(tagIds);
          return;
        }
        removeSubscriptionTagsHelper =
                new RemoveSubscriptionTags(subscriptionId, this.channelId, getSharedPreferences(getContext()), listener,
                        tagIds);
        removeSubscriptionTagsHelper.removeSubscriptionTags();
      } else {
        Logger.d(LOG_TAG, "removeSubscriptionTagTrackingImplementation: There is no subscription for CleverPush SDK.");
        notifyNoSubscriptionFailure(listener);
      }
    });
  }

  public void setSubscriptionTopics(String[] topicIds) {
    setSubscriptionTopics(topicIds, (CompletionListener) null);
  }

  public void setSubscriptionTopics(String[] topicIds, CompletionListener completionListener) {
    setSubscriptionTopics(topicIds, new CompletionFailureListener() {
      @Override
      public void onComplete() {
        if (completionListener != null) {
          completionListener.onComplete();
        }
      }

      @Override
      public void onFailure(Exception exception) {

      }
    });
  }

  public void setSubscriptionTopics(String[] topicIds, CompletionFailureListener completionListener) {
    new Thread(() -> {
      String channelId = getChannelId(getContext());
      if (isChannelIdInvalid(channelId, "setSubscriptionTopics")) {
        notifyCompletionFailure(completionListener, "Channel ID is null or empty.");
        return;
      }

      SharedPreferences sharedPreferences = getSharedPreferences(getContext());
      final int topicsVersion = sharedPreferences.getInt(CleverPushPreferences.SUBSCRIPTION_TOPICS_VERSION, 0) + 1;

      this.getSubscriptionId(subscriptionId -> {
        if (subscriptionId != null && !subscriptionId.isEmpty()) {
          JSONObject jsonBody = new JSONObject();
          try {
            JSONArray topicsArray = new JSONArray();
            for (String topicId : topicIds) {
              topicsArray.put(topicId);
            }

            jsonBody.put("channelId", channelId);
            jsonBody.put("topics", topicsArray);
            jsonBody.put("topicsVersion", topicsVersion);
            jsonBody.put("subscriptionId", subscriptionId);
          } catch (JSONException ex) {
            Logger.e(LOG_TAG, "Error creating setSubscriptionTopics request parameter", ex);
          }

          Logger.d(LOG_TAG, "setSubscriptionTopics: " + Arrays.toString(topicIds));

          CleverPushHttpClient.postWithRetry("/subscription/sync/" + getChannelId(getContext()), jsonBody,
              new SetSubscriptionTopicsResponseHandler(this).getResponseHandler(topicIds, completionListener, true));
        } else {
          Logger.d(LOG_TAG, "setSubscriptionTopics: There is no subscription for CleverPush SDK.");
          notifyNoSubscriptionFailure(completionListener);
        }
      });
    }).start();
  }

  private synchronized void processAddAttributeQueue() {
    if (requestAddAttributeQueue.isEmpty()) {
      isProcessingAddAttributeQueue = false; // No more requests to process
      return;
    }

    isProcessingAddAttributeQueue = true;

    SubscriptionAttributeTagRequest request = requestAddAttributeQueue.poll();

    if (request != null) {
      if (request.getValue() != null) {
        setSubscriptionAttributeObject(request.getAttributeId(), request.getValue(),
                new SetSubscriptionAttributeResponseHandler(this::processAddAttributeQueue));
      } else if (request.getValues() != null) {
        setSubscriptionAttributeObject(request.getAttributeId(), request.getValues(),
                new SetSubscriptionAttributeResponseHandler(this::processAddAttributeQueue));
      }
    }
  }

  public synchronized void setSubscriptionAttribute(String attributeId, String value) {
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forAttributeValue(attributeId, value);
    requestAddAttributeQueue.add(req);
    if (!isProcessingAddAttributeQueue) {
      processAddAttributeQueue();
    }
  }

  public synchronized void setSubscriptionAttributes(Map<String, String> attributes) {
    for (Map.Entry<String, String> entry : attributes.entrySet()) {
      setSubscriptionAttribute(entry.getKey(), entry.getValue());
    }
  }

  public void setSubscriptionAttribute(String attributeId, String value, SetSubscriptionAttributeResponseHandler responseHandler) {
    this.setSubscriptionAttributeObject(attributeId, value, responseHandler);
  }

  public synchronized void setSubscriptionAttribute(String attributeId, String[] values) {
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forAttributeValues(attributeId, values);
    requestAddAttributeQueue.add(req);
    if (!isProcessingAddAttributeQueue) {
      processAddAttributeQueue();
    }
  }

  public void setSubscriptionAttribute(String attributeId, String[] values, SetSubscriptionAttributeResponseHandler responseHandler) {
    this.setSubscriptionAttributeObject(attributeId, values, responseHandler);
  }

  private void setSubscriptionAttributeObject(String attributeId, Object value, SetSubscriptionAttributeResponseHandler responseHandler) {
    this.waitForTrackingConsent(() -> new Thread(() -> this.setSubscriptionAttributeObjectImplementation(attributeId, value, responseHandler)).start());
  }

  private void setSubscriptionAttributeObjectImplementation(String attributeId, Object value, SetSubscriptionAttributeResponseHandler responseHandler) {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "setSubscriptionAttribute")) {
      if (responseHandler != null) {
        responseHandler.getResponseHandler(getSubscriptionAttributes())
            .onFailure(0, "Channel ID is null or empty.", null);
      }
      return;
    }

    this.getSubscriptionId(subscriptionId -> {
      if (subscriptionId != null && !subscriptionId.isEmpty()) {
        JSONObject jsonBody = getJsonObject();
        try {
          jsonBody.put("channelId", channelId);
          jsonBody.put("attributeId", attributeId);
          if (value instanceof String) {
            jsonBody.put("value", value);
          } else if (value instanceof String[]) {
            JSONArray jsonArray = new JSONArray();
            for (String attributeValue : (String[]) value) {
              jsonArray.put(attributeValue);
            }
            jsonBody.put("value", jsonArray);
          }
          jsonBody.put("subscriptionId", subscriptionId);
        } catch (JSONException ex) {
          Logger.e(LOG_TAG, "Error creating setSubscriptionAttributeObject request parameter", ex);
        }

        Map<String, Object> subscriptionAttributes = this.getSubscriptionAttributes();
        subscriptionAttributes.put(attributeId, value);
        CleverPushHttpClient.postWithRetry("/subscription/attribute", jsonBody, responseHandler.getResponseHandler(subscriptionAttributes));
      } else {
        Logger.d(LOG_TAG, "setSubscriptionAttribute: There is no subscription for CleverPush SDK.");
        if (responseHandler != null) {
          responseHandler.getResponseHandler(getSubscriptionAttributes())
              .onFailure(0, "There is no subscription for CleverPush SDK.", null);
        }
      }
    });
  }

  public synchronized void removeSubscriptionAttributes(String[] attributeIds) {
    if (attributeIds == null || attributeIds.length == 0) {
      return;
    }
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forAttributes(attributeIds);
    requestRemoveAttributeQueue.add(req);

    if (!isProcessingRemoveAttributeQueue) {
      processRemoveAttributeQueue();
    }
  }

  public synchronized void removeSubscriptionAttribute(String attributeId) {
    if (attributeId == null || attributeId.isEmpty()) {
      return;
    }
    SubscriptionAttributeTagRequest req = SubscriptionAttributeTagRequest.forAttribute(attributeId);
    requestRemoveAttributeQueue.add(req);
    if (!isProcessingRemoveAttributeQueue) {
      processRemoveAttributeQueue();
    }
  }

  public void removeSubscriptionAttribute(String attributeId, CompletionFailureListener listener) {
    removeSubscriptionAttributeTrackingConsent(listener, attributeId);
  }

  private void removeSubscriptionAttributeTrackingConsent(CompletionFailureListener listener, String... attributeIds) {
    startTrackingConsent(getRemoveSubscriptionAttributeSubscribedListener(listener, attributeIds));
  }

  private SubscribedListener getRemoveSubscriptionAttributeSubscribedListener(CompletionFailureListener listener,
                                                                                String... attributeIds) {
    return subscriptionId -> {
      if (removeSubscriptionAttributesHelper != null && !removeSubscriptionAttributesHelper.isFinished()) {
        removeSubscriptionAttributesHelper.addAttributeIds(attributeIds);
        return;
      }
      removeSubscriptionAttributesHelper =
          new RemoveSubscriptionAttributes(subscriptionId, this.channelId, getSharedPreferences(getContext()), listener,
              attributeIds);
      removeSubscriptionAttributesHelper.removeSubscriptionAttributes();
    };
  }

  private synchronized void processRemoveAttributeQueue() {
    if (requestRemoveAttributeQueue.isEmpty()) {
      isProcessingRemoveAttributeQueue = false;
      return;
    }

    isProcessingRemoveAttributeQueue = true;
    SubscriptionAttributeTagRequest request = requestRemoveAttributeQueue.poll();

    if (request != null) {
      CompletionFailureListener queueListener = new CompletionFailureListener() {
        @Override
        public void onComplete() {
          processRemoveAttributeQueue();
        }

        @Override
        public void onFailure(Exception exception) {
          processRemoveAttributeQueue();
        }
      };
      if (request.getAttributeId() != null) {
        removeSubscriptionAttributeTrackingConsent(queueListener, request.getAttributeId());
      } else if (request.getAttributeIds() != null && request.getAttributeIds().length > 0) {
        removeSubscriptionAttributeTrackingConsent(queueListener, request.getAttributeIds());
      }
    }
  }

  public void pushSubscriptionAttributeValue(String attributeId, String value) {
    this.waitForTrackingConsent(() -> new Thread(() -> this.getSubscriptionId(subscriptionId -> {
      String channelId = getChannelId(getContext());
      if (isChannelIdInvalid(channelId, "pushSubscriptionAttributeValue"))
        return;

      if (subscriptionId != null && !subscriptionId.isEmpty()) {
        JSONObject jsonBody = new JSONObject();
        try {
          jsonBody.put("channelId", channelId);
          jsonBody.put("attributeId", attributeId);
          jsonBody.put("value", value);
          jsonBody.put("subscriptionId", subscriptionId);
        } catch (JSONException ex) {
          Logger.e(LOG_TAG,  "Error creating pushSubscriptionAttributeValue request parameter", ex);
        }

        Map<String, Object> subscriptionAttributes = this.getSubscriptionAttributes();

        ArrayList<String> arrayList = new ArrayList<>();
        try {
          JSONArray arrayValue = (JSONArray) subscriptionAttributes.get(attributeId);
          if (arrayValue != null) {
            Mapper<JSONArray, Collection<String>> jsonArrayToListMapper = new SubscriptionToListMapper();
            arrayList.addAll(jsonArrayToListMapper.toValue(arrayValue));
          }
        } catch (Exception ex) {
          Logger.e(LOG_TAG, "pushSubscriptionAttributeValue: Error processing attribute values", ex);
        }

        arrayList.add(value);
        String[] arrayString = arrayList.toArray(new String[0]);
        if (arrayString == null) {
          return;
        }
        subscriptionAttributes.put(attributeId, arrayString);

        CleverPushHttpClient.postWithRetry("/subscription/attribute/push-value", jsonBody,
            pushSubscriptionAttributeValueResponseHandler(subscriptionAttributes));
      } else {
        Logger.d(LOG_TAG, "pushSubscriptionAttributeValue: There is no subscription for CleverPush SDK.");
      }
    })).start());
  }

  private CleverPushHttpClient.ResponseHandler pushSubscriptionAttributeValueResponseHandler(
      Map<String, Object> subscriptionAttributes) {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    return new CleverPushHttpClient.ResponseHandler() {
      @Override
      public void onSuccess(String response) {
        try {
          if (sharedPreferences != null) {
            JSONObject jsonObject = new JSONObject(subscriptionAttributes);
            String jsonString = jsonObject.toString();
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.remove(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES).apply();
            editor.putString(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES, jsonString);
            editor.apply();
          }
        } catch (Exception ex) {
          Logger.e(LOG_TAG,  "pushSubscriptionAttributeValueResponseHandler onSuccess: Error updating subscription attributes in SharedPreferences", ex);
        }
      }

      @Override
      public void onFailure(int statusCode, String response, Throwable throwable) {
        if (throwable != null) {
          Logger.e(LOG_TAG, "Error pushing attribute value" +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response +
                  "\nError: " + throwable.getMessage()
          );
        } else {
          Logger.e(LOG_TAG, "Error pushing attribute value" +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response
          );
        }
      }
    };
  }

  public void pullSubscriptionAttributeValue(String attributeId, String value) {
    this.waitForTrackingConsent(() -> new Thread(() -> this.getSubscriptionId(subscriptionId -> {
      String channelId = getChannelId(getContext());
      if (isChannelIdInvalid(channelId, "pullSubscriptionAttributeValue"))
        return;

      if (subscriptionId != null && !subscriptionId.isEmpty()) {
        JSONObject jsonBody = new JSONObject();
        try {
          jsonBody.put("channelId", channelId);
          jsonBody.put("attributeId", attributeId);
          jsonBody.put("value", value);
          jsonBody.put("subscriptionId", subscriptionId);
        } catch (JSONException ex) {
          Logger.e(LOG_TAG, "Error creating pullSubscriptionAttributeValue request parameter", ex);
        }

        Map<String, Object> subscriptionAttributes = this.getSubscriptionAttributes();

        ArrayList<String> arrayList = new ArrayList<>();

        try {
          JSONArray arrayValue = (JSONArray) subscriptionAttributes.get(attributeId);
          Mapper<JSONArray, Collection<String>> jsonArrayToListMapper = new SubscriptionToListMapper();
          arrayList.addAll(jsonArrayToListMapper.toValue(arrayValue));
        } catch (Exception ex) {
          Logger.e(LOG_TAG, "pullSubscriptionAttributeValue: Error processing attribute values", ex);
        }
        arrayList.remove(value);

        String[] arrayString = arrayList.toArray(new String[0]);
        if (arrayString == null) {
          return;
        }
        subscriptionAttributes.put(attributeId, arrayString);

        CleverPushHttpClient.postWithRetry("/subscription/attribute/pull-value", jsonBody,
            pullSubscriptionAttributeValueResponseHandler(subscriptionAttributes));
      } else {
        Logger.d(LOG_TAG, "pullSubscriptionAttributeValue: There is no subscription for CleverPush SDK.");
      }
    })).start());
  }

  private CleverPushHttpClient.ResponseHandler pullSubscriptionAttributeValueResponseHandler(
      Map<String, Object> subscriptionAttributes) {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    return new CleverPushHttpClient.ResponseHandler() {
      @Override
      public void onSuccess(String response) {
        try {
          if (sharedPreferences != null) {
            JSONObject jsonObject = new JSONObject(subscriptionAttributes);
            String jsonString = jsonObject.toString();
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.remove(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES).apply();
            editor.putString(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES, jsonString);
            editor.apply();
          }
        } catch (Exception ex) {
          Logger.e(LOG_TAG, "pullSubscriptionAttributeValueResponseHandler onSuccess: Error updating subscription attributes in SharedPreferences", ex);
        }
      }

      @Override
      public void onFailure(int statusCode, String response, Throwable throwable) {
        if (throwable != null) {
          Logger.e(LOG_TAG, "Error pulling attribute value" +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response +
                  "\nError: " + throwable.getMessage()
          );
        } else {
          Logger.e(LOG_TAG, "Error pulling attribute value" +
                  "\nStatus code: " + statusCode +
                  "\nResponse: " + response
          );
        }
      }
    };
  }

  public boolean hasSubscriptionAttributeValue(String attributeId, String value) {
    Map<String, Object> subscriptionAttributes = this.getSubscriptionAttributes();

    ArrayList<String> arrayList = new ArrayList<>();
    try {
      JSONArray arrayValue = (JSONArray) subscriptionAttributes.get(attributeId);
      Mapper<JSONArray, Collection<String>> jsonArrayToListMapper = new SubscriptionToListMapper();
      arrayList.addAll(jsonArrayToListMapper.toValue(arrayValue));
    } catch (Exception ex) {
      Logger.e(LOG_TAG, "hasSubscriptionAttributeValue: Error checking subscription attribute value", ex);
    }

    return arrayList.contains(value);
  }

  public void trySubscriptionSync() {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    int currentTime = (int) (System.currentTimeMillis() / MILLISECONDS_PER_SECOND);
    int lastSync = sharedPreferences.getInt(CleverPushPreferences.SUBSCRIPTION_LAST_SYNC, 0);
    int nextSync = lastSync + 5; // allow sync every 5s
    String subscriptionId = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_ID, null);
    if (!isSubscriptionInProgress() && subscriptionId != null && nextSync < currentTime) {
      this.subscribe(false);
    }
  }

  public void setSubscriptionLanguage(String language) {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    String currentLanguage = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_LANGUAGE, null);
    if (currentLanguage == null || language != null && !currentLanguage.equals(language)) {
      SharedPreferences.Editor editor = sharedPreferences.edit();
      editor.remove(CleverPushPreferences.SUBSCRIPTION_LANGUAGE).apply();
      editor.putString(CleverPushPreferences.SUBSCRIPTION_LANGUAGE, language);
      editor.apply();

      this.trySubscriptionSync();
    }
  }

  public void setSubscriptionCountry(String country) {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    String currentCountry = sharedPreferences.getString(CleverPushPreferences.SUBSCRIPTION_COUNTRY, null);
    if (currentCountry == null || country != null && !currentCountry.equals(country)) {
      SharedPreferences.Editor editor = sharedPreferences.edit();
      editor.remove(CleverPushPreferences.SUBSCRIPTION_COUNTRY).apply();
      editor.putString(CleverPushPreferences.SUBSCRIPTION_COUNTRY, country);
      editor.apply();

      this.trySubscriptionSync();
    }
  }

  public Set<Notification> getNotifications() {
    return StoredNotificationsService.getNotifications(getSharedPreferences(getContext()));
  }

  public void getNotifications(NotificationsCallbackListener notificationsCallbackListener) {
    StoredNotificationsService.getNotifications(getSharedPreferences(getContext()), notificationsCallbackListener);
  }

  public void setMaximumNotificationCount(int limit) {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    sharedPreferences.edit().putInt(CleverPushPreferences.MAXIMUM_NOTIFICATION_COUNT, limit).apply();
  }

  public void getNotifications(boolean combineWithApi,
                               NotificationsCallbackListener notificationsCallbackListener) {
    StoredNotificationsService.getNotifications(combineWithApi, getSharedPreferences(getContext()), notificationsCallbackListener, this.channelId);
  }

  public StoredNotificationsCursor getCombinedNotifications(int pageSize) {
    return StoredNotificationsService.getCombinedNotifications(this.channelId, getSharedPreferences(getContext()),
        pageSize);
  }

  public void removeNotification(String notificationId) {
    removeNotification(notificationId, false);
  }

  public void removeNotification(String notificationId, boolean removeFromNotificationCenter) {
    List<Notification> notifications = new ArrayList<Notification>(
            StoredNotificationsService.getNotificationsFromLocal(getSharedPreferences(getContext())));
    int requestId = 0;
    String tag = "";
    String removedGroupKey = null;

    for (int i = 0; i < notifications.size(); i++) {
      if (notificationId.equalsIgnoreCase(notifications.get(i).id)) {
        try {
          String groupId;
          if (notifications.get(i).getCategory() != null) {
            groupId = notifications.get(i).getCategory().getId();
          } else {
            groupId = "default";
          }
          removedGroupKey = (groupId != null && !groupId.isEmpty())
                  ? ("cleverpush_group_" + groupId)
                  : "cleverpush_group_undefined";
        } catch (Exception ignore) {
          removedGroupKey = null;
        }
        requestId = notifications.get(i).getRequestId();
        tag = notifications.get(i).getTag();
        notifications.remove(i);
      }
    }
    getSharedPreferences(getContext()).edit().putString(CleverPushPreferences.NOTIFICATIONS_JSON,
            new Gson().toJson(notifications, new TypeToken<List<Notification>>() {
            }.getType())).apply();

    if (removeFromNotificationCenter) {
      try {
        if (requestId != 0) {
          NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
          if (notificationManager != null) {
            notificationManager.cancel(tag, requestId);
          }
        }
        removeGroupSummaries(removedGroupKey, tag, requestId);
      } catch (Exception e) {
        Logger.e(LOG_TAG, "Error while removing notification from notification center. " + e.getLocalizedMessage(), e);
      }
    }
  }

  private void removeGroupSummaries(String removedNotificationGroupKey, String removedNotificationTag, int removedNotificationId) {
    try {
      if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
        StatusBarNotification[] activeStatusBarNotifications = BadgeHelper.getActiveNotifications(context);
        java.util.Map<String, Integer> groupKeyToChildNotificationCount = new java.util.HashMap<>();

        for (StatusBarNotification statusBarNotification : activeStatusBarNotifications) {
          if (BadgeHelper.isGroupSummary(statusBarNotification)) {
            continue;
          }
          // Skip counting the just-removed child if the system still reports it as active
          if (removedNotificationTag != null && statusBarNotification.getTag() != null &&
                  removedNotificationId != 0 && removedNotificationTag.equals(statusBarNotification.getTag()) &&
                  removedNotificationId == statusBarNotification.getId()) {
            continue;
          }
          String groupKey = statusBarNotification.getNotification() != null ? statusBarNotification.getNotification().getGroup() : null;
          if (groupKey == null) {
            continue;
          }
          Integer count = groupKeyToChildNotificationCount.get(groupKey);
          groupKeyToChildNotificationCount.put(groupKey, count == null ? 1 : count + 1);
        }

        NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        for (StatusBarNotification statusBarNotification : activeStatusBarNotifications) {
          if (!BadgeHelper.isGroupSummary(statusBarNotification)) {
            continue;
          }
          String groupKey = statusBarNotification.getNotification() != null ? statusBarNotification.getNotification().getGroup() : null;
          // If a specific group key is provided, only consider summaries for that group
          if (removedNotificationGroupKey != null && groupKey != null && !removedNotificationGroupKey.equals(groupKey)) {
            continue;
          }
          int remaining = groupKey != null && groupKeyToChildNotificationCount.get(groupKey) != null ? groupKeyToChildNotificationCount.get(groupKey) : 0;
          if (remaining == 0 && notificationManager != null) {
            notificationManager.cancel(statusBarNotification.getTag(), statusBarNotification.getId());
          }
        }
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while cleaning up summary notifications. " + e.getMessage(), e);
    }
  }

  public void removeAllNotifications() {
    try {
      getSharedPreferences(getContext())
              .edit()
              .remove(CleverPushPreferences.NOTIFICATIONS_JSON)
              .remove(CleverPushPreferences.NOTIFICATIONS) // Remove deprecated storage to prevent fallback reads
              .apply();
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while removing all notifications", e);
    }
  }

  public void trackEvent(String eventName) {
    this.trackEvent(eventName, (Map<String, Object>) null);
  }

  public void trackEvent(String eventName, Float amount) {
    Map<String, Object> properties = new HashMap<>();
    properties.put("amount", amount);
    this.trackEvent(eventName, properties);
  }

  public void trackEvent(String eventName, Map<String, Object> properties) {
    this.getChannelConfig(channelConfig -> {
      if (channelConfig == null) {
        return;
      }

      String channelId = getChannelId(getContext());
      if (isChannelIdInvalid(channelId, "trackEvent"))
        return;

      try {
        JSONArray channelEvents = channelConfig.getJSONArray("channelEvents");
        JSONObject event = null;
        for (int i = 0; i < channelEvents.length(); i++) {
          JSONObject tryEvent = channelEvents.getJSONObject(i);
          if (tryEvent != null && tryEvent.getString("name").equals(eventName)) {
            event = tryEvent;
            break;
          }
        }

        if (event == null) {
          Logger.e(LOG_TAG, "Event not found");
          return;
        }

        String eventId = event.optString("_id");

        this.waitForTrackingConsent(() -> {
          this.getSubscriptionId(subscriptionId -> {
            if (subscriptionId != null && !subscriptionId.isEmpty()) {
              JSONObject jsonBody = new JSONObject();

              try {
                JSONObject propertiesObject = new JSONObject();
                if (properties != null) {
                  for (Map.Entry<String, Object> entry : properties.entrySet()) {
                    propertiesObject.put(entry.getKey(), entry.getValue() != null ? entry.getValue() : JSONObject.NULL);
                  }
                }

                jsonBody.put("channelId", channelId);
                jsonBody.put("eventId", eventId);
                jsonBody.put("properties", propertiesObject);
                jsonBody.put("subscriptionId", subscriptionId);

                SharedPreferences sharedPreferences = getSharedPreferences(getContext());
                String lastClickedNotificationId = sharedPreferences.getString(CleverPushPreferences.LAST_CLICKED_NOTIFICATION_ID, null);
                String lastClickedNotificationTime = sharedPreferences.getString(CleverPushPreferences.LAST_CLICKED_NOTIFICATION_TIME, null);

                if (lastClickedNotificationId != null && !lastClickedNotificationId.isEmpty() && isWithin24Hours(lastClickedNotificationTime)) {
                  jsonBody.put("notificationId", lastClickedNotificationId);
                }

                DeepLinkTracker.addAttributionToEvent(jsonBody, sharedPreferences);
              } catch (JSONException ex) {
                Logger.e(LOG_TAG, "Error creating trackEvent request parameter", ex);
              }

              CleverPushHttpClient.postWithRetry("/subscription/conversion", jsonBody,
                      new TrackEventResponseHandler().getResponseHandler(eventName));
            } else {
              Logger.d(LOG_TAG, "trackEvent: There is no subscription for CleverPush SDK.");
            }
          });
        });

        if (properties != null) {
          for (Map.Entry<String, Object> entry : properties.entrySet()) {
            Object value = entry.getValue();
            handleBannerTrackEvent(eventId, entry.getKey(), value != null ? value.toString() : "");
          }
        } else {
          handleBannerTrackEvent(eventId, "", "");
        }

        TriggeredEvent triggeredEvent = new TriggeredEvent(eventId, properties);
        if (getAppBannerModule() == null) {
          pendingAppBannerEvents.add(triggeredEvent);
          return;
        }
        getAppBannerModule().triggerEvent(triggeredEvent);
      } catch (Exception ex) {
        String message = "Track event failed because of error";
        Logger.e(LOG_TAG, message, ex);
      }
    });
  }

  private void handleBannerTrackEvent(String eventId, String eventProperty, String eventPropertyValue) {
    ArrayList<TableBannerTrackEvent> bannerTrackEvents = (ArrayList<TableBannerTrackEvent>) DatabaseClient.getInstance(CleverPush.context)
        .getAppDatabase()
        .trackEventDao()
        .getBannerTrackEvent(eventId, eventProperty, eventPropertyValue);

    if (bannerTrackEvents.size() > 0) {
      DatabaseClient.getInstance(CleverPush.context)
          .getAppDatabase()
          .trackEventDao()
          .increaseCount(eventId, getCurrentDateTime(), eventProperty, eventPropertyValue);
    }
  }

  public void triggerFollowUpEvent(String eventName) {
    this.triggerFollowUpEvent(eventName, null);
  }

  public void triggerFollowUpEvent(String eventName, Map<String, String> parameters) {
    this.waitForTrackingConsent(() -> {
      try {
        String channelId = getChannelId(getContext());
        if (isChannelIdInvalid(channelId, "triggerFollowUpEvent"))
          return;

        this.getSubscriptionId(subscriptionId -> {
          if (subscriptionId != null && !subscriptionId.isEmpty()) {
            JSONObject jsonParameters = new JSONObject();
            if (parameters != null) {
              for (Map.Entry<String, String> entry : parameters.entrySet()) {
                try {
                  jsonParameters.put(entry.getKey(), entry.getValue());
                } catch (JSONException ex) {
                  Logger.e(LOG_TAG, ex.getMessage(), ex);
                }
              }
            }

            JSONObject jsonBody = new JSONObject();
            try {
              jsonBody.put("channelId", channelId);
              jsonBody.put("name", eventName);
              jsonBody.put("parameters", jsonParameters);
              jsonBody.put("subscriptionId", subscriptionId);
            } catch (JSONException ex) {
              Logger.e(LOG_TAG, "Error creating triggerFollowUpEvent request parameter", ex);
            }

            CleverPushHttpClient.postWithRetry("/subscription/event", jsonBody,
                new TriggerFollowUpEventResponseHandler().getResponseHandler(eventName));
          } else {
            Logger.d(LOG_TAG, "triggerFollowUpEvent: There is no subscription for CleverPush SDK.");
          }
        });
      } catch (Exception ex) {
        Logger.e(LOG_TAG, "Error in triggerFollowUpEvent", ex);
      }
    });
  }

  public void trackNotificationDelivered(String notificationId) {
    this.getSubscriptionId(subscriptionId -> this.trackNotificationDelivered(notificationId, subscriptionId));
  }

  public void trackNotificationDelivered(String notificationId, String subscriptionId) {
    JSONObject jsonBody = new JSONObject();
    try {
      jsonBody.put("notificationId", notificationId);
      jsonBody.put("subscriptionId", subscriptionId);
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error creating trackNotificationDelivered request parameter", e);
    }

    CleverPushHttpClient.postWithRetry("/notification/delivered", jsonBody, null);
  }

  public void trackNotificationClicked(String notificationId) {
    this.getSubscriptionId(subscriptionId -> this.trackNotificationClicked(notificationId, subscriptionId));
  }

  public void trackNotificationClicked(String notificationId, String subscriptionId) {
    trackNotificationClicked(notificationId, subscriptionId, null, null);
  }

  public void trackNotificationClicked(String notificationId, String subscriptionId, String channelId, String actionIndex) {
    if (channelId == null || channelId.isEmpty()) {
      channelId = getChannelId(getContext());
    }
    if (isChannelIdInvalid(channelId, "trackNotificationClicked"))
      return;

    JSONObject jsonBody = new JSONObject();
    try {
      jsonBody.put("notificationId", notificationId);
      jsonBody.put("subscriptionId", subscriptionId);
      jsonBody.put("channelId", channelId);
      if (actionIndex != null && !actionIndex.isEmpty()) {
        jsonBody.put("action", actionIndex);
      }
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error creating trackNotificationClicked request parameter", e);
    }

    CleverPushHttpClient.postWithRetry("/notification/clicked", jsonBody, null);

    SharedPreferences.Editor editor = getSharedPreferences(getContext()).edit();
    editor.putString(CleverPushPreferences.LAST_CLICKED_NOTIFICATION_ID, notificationId);
    editor.putString(CleverPushPreferences.LAST_CLICKED_NOTIFICATION_TIME, getCurrentDateTime());
    editor.apply();
  }

  public void showAppBanner(String bannerId) {
    showAppBanner(bannerId, null, true, null);
  }

  public void showAppBanner(String bannerId, AppBannerClosedListener appBannerClosedListener) {
    showAppBanner(bannerId, null, true, appBannerClosedListener);
  }

  private void showAppBanner(String bannerId, String notificationId, boolean force, AppBannerClosedListener appBannerClosedListener) {
    if (appBannerModule == null) {
      appBannerModule = getAppBannerModule();
    }
    appBannerModule.showBanner(bannerId, notificationId, force, appBannerClosedListener);
  }

  private void showAppBanner(String bannerId, String notificationId) {
    showAppBanner(bannerId, notificationId, false, null);
  }

  /**
   * This method may be called by the customer to ensure opt-in rates get calculated correctly.
   */
  public void setConfirmAlertShown() {
    String channelId = getChannelId(getContext());
    if (isChannelIdInvalid(channelId, "setConfirmAlertShown"))
      return;

    confirmAlertShown = true;

    JSONObject jsonBody = new JSONObject();
    try {
      jsonBody.put("channelId", channelId);
      jsonBody.put("platformName", "Android");
      jsonBody.put("browserType", "SDK");
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error creating channel confirm-alert request parameter.", e);
    }

    CleverPushHttpClient.postWithRetry("/channel/confirm-alert", jsonBody, null);
  }

  void showPendingTopicsDialog() {
    this.getChannelConfig(config -> {
      SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
      try {
        if (config != null && sharedPreferences.getBoolean(CleverPushPreferences.PENDING_TOPICS_DIALOG, false)) {
          final int topicsDialogSeconds = config.optInt("topicsDialogMinimumSeconds", 0);
          int topicsDialogSessions = config.optInt("topicsDialogMinimumSessions", 0);
          int topicsDialogDays = config.optInt("topicsDialogMinimumDays", 0);

          long currentUnixTime = System.currentTimeMillis() / MILLISECONDS_PER_SECOND;
          long allowedUnixTime =
              sharedPreferences.getLong(CleverPushPreferences.SUBSCRIPTION_CREATED_AT, 0) + (topicsDialogDays
                  * SECONDS_PER_DAY);
          int appOpens = sharedPreferences.getInt(CleverPushPreferences.APP_OPENS, 1);

          if (currentUnixTime >= allowedUnixTime && appOpens >= topicsDialogSessions) {
            getCurrentActivity().runOnUiThread(() -> {
              new Handler().postDelayed(() -> {
                if (sharedPreferences.getBoolean(CleverPushPreferences.PENDING_TOPICS_DIALOG, false)) {
                  SharedPreferences.Editor editor = sharedPreferences.edit();
                  editor.putBoolean(CleverPushPreferences.PENDING_TOPICS_DIALOG, false);
                  editor.apply();

                  this.showTopicsDialog();
                }
              }, topicsDialogSeconds * MILLISECONDS_PER_SECOND);
            });
          } else {
            if (isTopicDialogHasToShow) {
              isTopicDialogHasToShow = false;
              fireSubscribedListener(getSubscriptionId(CleverPush.context));
            }
          }
        } else {
          if (isTopicDialogHasToShow) {
            isTopicDialogHasToShow = false;
            fireSubscribedListener(getSubscriptionId(CleverPush.context));
          }
        }
      } catch (Exception ex) {
        Logger.d(LOG_TAG, "Error in showPendingTopicsDialog.", ex);
      }
    });
  }

  public void showTopicsDialog() {
    getActivityLifecycleListener().setActivityInitializedListener(() -> showTopicsDialog(getCurrentActivity()));
  }

  public void showTopicsDialog(Activity dialogActivity) {
    showTopicsDialog(dialogActivity, null);
  }

  public void showTopicsDialog(Activity dialogActivity, TopicsDialogListener topicsDialogListener) {
    try {
      if (android.os.Build.VERSION.SDK_INT <= Build.VERSION_CODES.M) {
        showTopicsDialog(dialogActivity, topicsDialogListener, androidx.appcompat.R.style.Theme_AppCompat_Dialog_Alert);
      } else {
        if (DarkModeHelper.isDarkModeEnabled(context)) {
          showTopicsDialog(dialogActivity, topicsDialogListener, android.R.style.Theme_Material_Dialog_Alert);
        } else {
          showTopicsDialog(dialogActivity, topicsDialogListener, android.R.style.Theme_Material_Light_Dialog_Alert);
        }
      }
    } catch (IllegalStateException ex) {
      showTopicsDialog(dialogActivity, topicsDialogListener, androidx.appcompat.R.style.Theme_AppCompat_Dialog_Alert);
    }
  }

  public void showTopicsDialog(Activity dialogActivity, TopicsDialogListener topicsDialogListener,
                               @StyleRes int themeResId) {
    showTopicsDialog(dialogActivity, topicsDialogListener, themeResId, false);
  }

  public void showTopicsDialog(Activity dialogActivity, TopicsDialogListener topicsDialogListener,
                               @StyleRes int themeResId, boolean isRecursiveCall) {
    try {
      // Ensure it will only be shown once at a time
      if (isShowingTopicsDialog()) {
        return;
      }

      this.getChannelConfig(channelConfig -> {
        if (channelConfig == null) {
          if (topicsDialogListener != null) {
            topicsDialogListener.callback(false);
          }
          showingTopicsDialog = false;
          return;
        }

        JSONArray channelTopics = channelConfig.optJSONArray("channelTopics");
        topicsDialogShowWhenNewAdded = channelConfig.optBoolean("topicsDialogShowWhenNewAdded");

        if (channelTopics == null || channelTopics.length() == 0) {
          Logger.w(LOG_TAG,
                  "CleverPush: showTopicsDialog: No topics found. Create some first in the CleverPush channel settings.");
          return;
        }

        dialogActivity.runOnUiThread(() -> {
          if (!instance.hasSubscriptionTopics()) {
            instance.setSubscriptionTopics(setUpSelectedTopicIds(channelTopics).toArray(new String[0]));
          }

          Set<String> selectedTopics = new HashSet<>(instance.getSubscriptionTopics());
          final boolean hasDeSelectAllInitial = this.hasDeSelectAll();
          boolean showUnsubscribeCheckbox = channelConfig.optBoolean("topicsDialogShowUnsubscribe", false);
          boolean topicsDialogBulkActions = channelConfig.optBoolean("topicsDialogBulkActions", false);

          LinearLayout checkboxLayout = getTopicCheckboxLayout();
          LinearLayout parentLayout = getTopicParentLayout();

          ScrollView scrollView = new ScrollView(context);
          LinearLayout.LayoutParams scrollViewLayoutParams =
                  new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                          LinearLayout.LayoutParams.WRAP_CONTENT);
          scrollViewLayoutParams.setMargins(45, 45, 45, 45);
          scrollView.setLayoutParams(scrollViewLayoutParams);
          scrollView.addView(parentLayout);

          CheckBox unsubscribeCheckbox = null;
          if (showUnsubscribeCheckbox) {
            unsubscribeCheckbox = getTopicCheckbox(getNightModeFlags(), context.getText(R.string.deselect_all));
          }

          setTopicCheckboxList(parentLayout, channelTopics, unsubscribeCheckbox, hasDeSelectAll(), getNightModeFlags(),
                  selectedTopics);

          if (topicsDialogBulkActions) {
            View bulkActionsView = getTopicBulkActionsLayout(parentLayout, unsubscribeCheckbox, getNightModeFlags());
            checkboxLayout.addView(bulkActionsView);
          }

          checkboxLayout.addView(scrollView);

          try {
            AlertDialog.Builder alertBuilder =
                    getTopicAlertBuilder(dialogActivity, topicsDialogListener, themeResId, channelConfig, channelTopics,
                            hasDeSelectAllInitial, checkboxLayout, unsubscribeCheckbox, selectedTopics);
            AlertDialog topicDialogAlert = alertBuilder.create();
            topicDialogAlert.setOnShowListener(dialog -> {
              Logger.d(LOG_TAG, "showTopicsDialog activity: " + dialogActivity.getClass().getCanonicalName());
              showingTopicsDialog = true;
            });
            if (topicDialogAlert != null) {
              topicDialogAlert.show();
            }
          } catch (Exception e) {
            Logger.d(LOG_TAG, "Error creating topic dialog alert", e);
            if (!isRecursiveCall) {
              if (DarkModeHelper.isDarkModeEnabled(context)) {
                showTopicsDialog(dialogActivity, topicsDialogListener, android.R.style.Theme_Material_Dialog_Alert, true);
              } else {
                showTopicsDialog(dialogActivity, topicsDialogListener, android.R.style.Theme_Material_Light_Dialog_Alert, true);
              }
            }
          }
        });

      });
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in showTopicsDialog", e);
    }
  }

  private int getNightModeFlags() {
    return getContext().getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
  }

  private AlertDialog.Builder getTopicAlertBuilder(Context dialogActivity, TopicsDialogListener topicsDialogListener,
                                                   int themeResId, JSONObject channelConfig, JSONArray channelTopics,
                                                   boolean hasDeSelectAllInitial, LinearLayout checkboxLayout,
                                                   CheckBox unsubscribeCheckbox, Set<String> selectedTopics) {
    AlertDialog.Builder alertBuilder = new AlertDialog.Builder(dialogActivity, themeResId);

    String headerTitle = null;
    if (channelConfig.has("confirmAlertSelectTopicsLaterTitle")) {
      try {
        headerTitle = channelConfig.getString("confirmAlertSelectTopicsLaterTitle");
      } catch (Exception e) {
        Logger.e(LOG_TAG, "Error while getting header title from channel config.", e);
      }
    }
    if (headerTitle == null || headerTitle.isEmpty()) {
      headerTitle = CleverPush.context.getResources().getString(R.string.topics_dialog_title);
    }

    String saveText = null;
    if (channelConfig.has("confirmAlertSelectTopicsSaveText")) {
      try {
        saveText = channelConfig.getString("confirmAlertSelectTopicsSaveText");
      } catch (Exception e) {
        Logger.e(LOG_TAG, "Error while getting save button text from channel config.", e);
      }
    }

    if (saveText == null || saveText.isEmpty()) {
      saveText = CleverPush.context.getResources().getString(R.string.save);
    }

    alertBuilder.setTitle(headerTitle);
    alertBuilder.setView(checkboxLayout);

    alertBuilder.setOnDismissListener(dialogInterface -> {
      updateTopicLastCheckedTime();
      showingTopicsDialog = false;
      topicBulkActionsUpdater = null;
    });

    alertBuilder.setNegativeButton(CleverPush.context.getResources().getString(R.string.cancel),
        (dialogInterface, i) -> {
          if (topicsDialogListener != null) {
            topicsDialogListener.callback(false);
          }

          if (isTopicDialogHasToShow) {
            isTopicDialogHasToShow = false;
            fireSubscribedListener(getSubscriptionId(CleverPush.context));
          }
          showingTopicsDialog = false;
        });

    alertBuilder.setPositiveButton(saveText, (dialogInterface, i) -> {
      if (unsubscribeCheckbox != null && unsubscribeCheckbox.isChecked()) {
        unsubscribe();
        setDeSelectAll(true);
        selectedTopics.clear();
        for (int j = 0; j < channelTopics.length(); j++) {
          try {
            JSONObject channelTopic = (JSONObject) channelTopics.get(j);
            channelTopic.put("defaultUnchecked", true);
          } catch (JSONException e) {
            Logger.e(LOG_TAG, "getTopicAlertBuilder: Error while updating channelTopics.", e);
          }
        }
      } else {
        if (unsubscribeCheckbox != null && hasDeSelectAllInitial) {
          setDeSelectAll(false);
          subscriptionId = null;
          isSubscribeForTopicsDialog = true;
          this.subscribe(true);
        } else if (unsubscribeCheckbox == null && subscriptionId == null) {
          isSubscribeForTopicsDialog = true;
          this.subscribe(true);
        }

        isTopicDialogAPICalled = true;
        CleverPush.getInstance(CleverPush.context).setSubscriptionTopics(selectedTopics.toArray(new String[0]));
      }

      dialogInterface.dismiss();

      if (topicsDialogListener != null) {
        topicsDialogListener.callback(true);
      }
      showingTopicsDialog = false;
    });
    return alertBuilder;
  }

  private CheckBox getTopicCheckbox(int nightModeFlags, CharSequence text) {
    CheckBox checkBox = new CheckBox(CleverPush.context);
    checkBox.setText(text);
    if (!this.disableNightModeAdaption && nightModeFlags == Configuration.UI_MODE_NIGHT_YES) {
      checkBox.setTextColor(Color.WHITE);
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        checkBox.setButtonTintList(ColorStateList.valueOf(Color.WHITE));
      }
    }
    return checkBox;
  }

  @Nullable
  private TextView getTopicDescriptionView(int nightModeFlags, JSONObject topic) {
    String description = ChannelTopic.parseDescription(topic);
    if (description == null) {
      return null;
    }

    TextView descriptionView = new TextView(CleverPush.context);
    descriptionView.setText(description);
    descriptionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);

    if (!this.disableNightModeAdaption && nightModeFlags == Configuration.UI_MODE_NIGHT_YES) {
      descriptionView.setTextColor(Color.argb(179, 255, 255, 255));
    } else {
      descriptionView.setTextColor(Color.parseColor("#757575"));
    }

    int startMarginPx = (int) TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 32f, CleverPush.context.getResources().getDisplayMetrics());
    int bottomMarginPx = (int) TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 6f, CleverPush.context.getResources().getDisplayMetrics());

    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    params.setMarginStart(startMarginPx);
    params.bottomMargin = bottomMarginPx;
    descriptionView.setLayoutParams(params);

    return descriptionView;
  }

  private LinearLayout getTopicParentLayout() {
    LinearLayout parentLayout = new LinearLayout(context);
    LinearLayout.LayoutParams parentLayoutParams =
        new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    parentLayout.setLayoutParams(parentLayoutParams);
    parentLayout.setOrientation(LinearLayout.VERTICAL);
    return parentLayout;
  }

  private LinearLayout getTopicCheckboxLayout() {
    LinearLayout checkboxLayout = new LinearLayout(context);
    checkboxLayout.setLayoutParams(
        new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    checkboxLayout.setOrientation(LinearLayout.VERTICAL);
    return checkboxLayout;
  }

  /**
   * Builds a horizontal "Select All" / "Remove All" header that is displayed above the topic
   * checkbox list when the channel configuration has {@code topicsDialogBulkActions} enabled.
   * Both buttons are disabled (greyed out) when their action would be a no-op (all checked /
   * none checked).
   */
  private View getTopicBulkActionsLayout(LinearLayout parentLayout, CheckBox unsubscribeCheckbox,
                                         int nightModeFlags) {
    LinearLayout bulkActionsLayout = new LinearLayout(context);
    LinearLayout.LayoutParams bulkActionsLayoutParams = new LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    bulkActionsLayoutParams.setMargins(45, 30, 45, 0);
    bulkActionsLayout.setLayoutParams(bulkActionsLayoutParams);
    bulkActionsLayout.setOrientation(LinearLayout.HORIZONTAL);

    Button selectAllButton = getTopicBulkActionButton(R.string.select_all, Gravity.START, nightModeFlags);
    selectAllButton.setOnClickListener(v ->
        setAllTopicCheckboxesChecked(parentLayout, unsubscribeCheckbox, true));

    Button removeAllButton = getTopicBulkActionButton(R.string.remove_all, Gravity.END, nightModeFlags);
    removeAllButton.setOnClickListener(v ->
        setAllTopicCheckboxesChecked(parentLayout, unsubscribeCheckbox, false));

    bulkActionsLayout.addView(selectAllButton);
    bulkActionsLayout.addView(removeAllButton);

    topicBulkActionsUpdater = () -> {
      int[] counts = countTopicCheckboxes(parentLayout, unsubscribeCheckbox);
      int total = counts[0];
      int checked = counts[1];
      selectAllButton.setEnabled(total > 0 && checked < total);
      removeAllButton.setEnabled(checked > 0);
    };
    topicBulkActionsUpdater.run();

    return bulkActionsLayout;
  }

  /**
   * Creates a borderless {@link Button} used as a bulk action entry inside the topics dialog.
   * The text color follows the same night-mode adaption as {@link #getTopicCheckbox}, and uses
   * a {@link ColorStateList} so the disabled state is automatically rendered with a dimmer
   * color when the button is disabled via {@link Button#setEnabled(boolean)}.
   */
  private Button getTopicBulkActionButton(int textResId, int gravity, int nightModeFlags) {
    Button button = new Button(context);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    button.setLayoutParams(params);
    button.setText(textResId);
    button.setAllCaps(false);
    button.setBackground(null);
    button.setPadding(0, 16, 0, 16);
    button.setGravity(gravity | Gravity.CENTER_VERTICAL);

    int enabledColor;
    int disabledColor;
    if (!this.disableNightModeAdaption && nightModeFlags == Configuration.UI_MODE_NIGHT_YES) {
      enabledColor = Color.WHITE;
      disabledColor = Color.argb(102, 255, 255, 255);
    } else {
      enabledColor = button.getCurrentTextColor();
      disabledColor = Color.argb(102, 0, 0, 0);
    }
    ColorStateList textColors = new ColorStateList(
        new int[][] {
            new int[] {-android.R.attr.state_enabled},
            new int[0]
        },
        new int[] {disabledColor, enabledColor}
    );
    button.setTextColor(textColors);
    return button;
  }

  /**
   * Recursively toggles every topic checkbox under {@code parentLayout} to the given state.
   * The unsubscribe checkbox (if present) is skipped so that its state is only updated by the
   * existing {@link #toggleCheckedTopic} side effects.
   *
   * <p>The checkboxes are snapshotted before any state change is applied because each
   * {@link CheckBox#setChecked(boolean)} call may cascade into
   * {@link #toggleCheckedTopic} and, when the last selected topic is removed, into the
   * {@code unsubscribeCheckbox} listener which rebuilds the entire {@code parentLayout} via
   * {@link #setTopicCheckboxList}. Iterating the live view hierarchy by index in that case
   * would trigger an {@link IndexOutOfBoundsException} or skip / re-toggle freshly added
   * children (CP-11581).</p>
   */
  private void setAllTopicCheckboxesChecked(ViewGroup parentLayout, CheckBox unsubscribeCheckbox,
                                            boolean checked) {
    List<CheckBox> checkboxes = new ArrayList<>();
    collectTopicCheckboxes(parentLayout, unsubscribeCheckbox, checkboxes);
    for (CheckBox checkbox : checkboxes) {
      checkbox.setChecked(checked);
    }
  }

  /**
   * Recursively collects every topic checkbox under {@code parentLayout} (excluding
   * {@code unsubscribeCheckbox}) into {@code checkboxes}. This snapshot lets bulk actions
   * iterate without being affected by view-hierarchy mutations triggered by listeners.
   */
  private void collectTopicCheckboxes(ViewGroup parentLayout, CheckBox unsubscribeCheckbox,
                                      List<CheckBox> checkboxes) {
    for (int i = 0; i < parentLayout.getChildCount(); i++) {
      View child = parentLayout.getChildAt(i);
      if (child instanceof CheckBox) {
        if (child == unsubscribeCheckbox) {
          continue;
        }
        checkboxes.add((CheckBox) child);
      } else if (child instanceof ViewGroup) {
        collectTopicCheckboxes((ViewGroup) child, unsubscribeCheckbox, checkboxes);
      }
    }
  }

  /**
   * Counts the total number of topic checkboxes (excluding {@code unsubscribeCheckbox}) and how
   * many of them are currently checked. Returns {@code [total, checked]}.
   */
  private int[] countTopicCheckboxes(ViewGroup parentLayout, CheckBox unsubscribeCheckbox) {
    int total = 0;
    int checked = 0;
    for (int i = 0; i < parentLayout.getChildCount(); i++) {
      View child = parentLayout.getChildAt(i);
      if (child instanceof CheckBox) {
        if (child == unsubscribeCheckbox) {
          continue;
        }
        total++;
        if (((CheckBox) child).isChecked()) {
          checked++;
        }
      } else if (child instanceof ViewGroup) {
        int[] sub = countTopicCheckboxes((ViewGroup) child, unsubscribeCheckbox);
        total += sub[0];
        checked += sub[1];
      }
    }
    return new int[] {total, checked};
  }

  /**
   * Will create list of checkbox for the topics.
   *
   * @param parentLayout   parent layout to add checkboxes
   * @param channelTopics  topics from the channel
   * @param deselectAll    is deselectall checkbox is checked or not
   * @param nightModeFlags flag if there is night mode
   * @param selectedTopics selectedTopics
   */
  void setTopicCheckboxList(LinearLayout parentLayout, JSONArray channelTopics, CheckBox unsubscribeCheckbox,
                            boolean deselectAll, int nightModeFlags, Set<String> selectedTopics) {
    parentLayout.removeAllViews();

    if (unsubscribeCheckbox != null) {
      unsubscribeCheckbox.setChecked(deselectAll);
      parentLayout.addView(unsubscribeCheckbox);
      unsubscribeCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
        if (isChecked) {
          setTopicCheckboxList(parentLayout, channelTopics, unsubscribeCheckbox, true, nightModeFlags, selectedTopics);
        }
      });
    }

    setupTopicParentCheckboxes(parentLayout, unsubscribeCheckbox, channelTopics, deselectAll, nightModeFlags,
        selectedTopics);

    if (topicBulkActionsUpdater != null) {
      topicBulkActionsUpdater.run();
    }
  }

  private boolean isTopicCheckboxChecked(Set<String> selectedTopics, JSONObject topic) {
    String id = topic.optString("_id");
    boolean defaultUnchecked = false;
    try {
      defaultUnchecked = topic.optBoolean("defaultUnchecked");
    } catch (Exception ignored) {
    }
    boolean defaultUncheckedAndEmptyTopics = selectedTopics.size() == 0 && !defaultUnchecked && !this.isSubscribed();
    return defaultUncheckedAndEmptyTopics || selectedTopics.contains(id);
  }

  public void setupTopicParentCheckboxes(LinearLayout parentLayout, CheckBox unsubscribeCheckbox,
                                         JSONArray channelTopics, boolean deselectAll, int nightModeFlags,
                                         Set<String> selectedTopics) {
    try {
      for (int i = 0; i < channelTopics.length(); i++) {
        JSONObject topic = channelTopics.getJSONObject(i);
        if (topic != null) {
          String id = topic.getString("_id");

          CheckBox checkbox = getTopicCheckbox(nightModeFlags, getTopicCheckboxText(topic));
          if (!hasDeSelectAll() && !deselectAll) {
            checkbox.setChecked(this.isTopicCheckboxChecked(selectedTopics, topic));
          }

          if (topic.has("parentTopic") && topic.optString("parentTopic").length() > 0) {
            continue;
          }

          parentLayout.addView(checkbox);
          TextView descriptionView = getTopicDescriptionView(nightModeFlags, topic);
          if (descriptionView != null) {
            parentLayout.addView(descriptionView);
          }
          setupTopicChildCheckboxes(parentLayout, unsubscribeCheckbox, channelTopics, deselectAll, nightModeFlags,
              selectedTopics, id, checkbox);
        } else {
          Logger.e(LOG_TAG, "Topic is null at index " + i);
        }
      }
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error while setting up parent topics checkboxes.", e);
    }
  }

  private void toggleCheckedTopic(Set<String> selectedTopics, String id, boolean isChecked,
                                  CheckBox unsubscribeCheckbox, Set<String> childTopicIds) {
    if (isChecked) {
      selectedTopics.add(id);
      if (unsubscribeCheckbox != null) {
        unsubscribeCheckbox.setChecked(false);
      }
    } else {
      selectedTopics.remove(id);
      if (childTopicIds != null) {
        for (String childId : childTopicIds) {
          selectedTopics.remove(childId);
        }
      }
    }
    if (selectedTopics.size() == 0 && unsubscribeCheckbox != null) {
      unsubscribeCheckbox.setChecked(true);
    }
    if (topicBulkActionsUpdater != null) {
      topicBulkActionsUpdater.run();
    }
  }

  private void setupTopicChildCheckboxes(LinearLayout parentLayout, CheckBox unsubscribeCheckbox,
                                         JSONArray channelTopics, boolean deselectAll, int nightModeFlags,
                                         Set<String> selectedTopics, String id, CheckBox checkbox) {
    try {
      Set<String> childTopicIds = new HashSet<>();
      List<String> childTopicIdList = new ArrayList<>();
      List<CheckBox> childCheckboxes = new ArrayList<>();

      LinearLayout childLayout = new LinearLayout(context);
      LinearLayout.LayoutParams childLayoutParams =
              new LinearLayout.LayoutParams(
                      LinearLayout.LayoutParams.MATCH_PARENT,
                      LinearLayout.LayoutParams.WRAP_CONTENT);
      childLayoutParams.setMargins(65, 0, 0, 20);
      childLayout.setLayoutParams(childLayoutParams);
      childLayout.setOrientation(LinearLayout.VERTICAL);

      // Create child checkboxes.
      for (int j = 0; j < channelTopics.length(); j++) {
        JSONObject childTopic = channelTopics.getJSONObject(j);

        if (childTopic != null && childTopic.optString("parentTopic").equals(id)) {
          String childId = childTopic.optString("_id");

          childTopicIds.add(childId);
          childTopicIdList.add(childId);

          CheckBox childCheckbox =
                  getTopicCheckbox(nightModeFlags, getTopicCheckboxText(childTopic));

          if (!hasDeSelectAll() && !deselectAll) {
            childCheckbox.setChecked(isTopicCheckboxChecked(selectedTopics, childTopic));
          }

          childCheckboxes.add(childCheckbox);
          childLayout.addView(childCheckbox);
          TextView childDescriptionView = getTopicDescriptionView(nightModeFlags, childTopic);
          if (childDescriptionView != null) {
            childLayout.addView(childDescriptionView);
          }
        }
      }

      final boolean hasChildren = !childCheckboxes.isEmpty();

      // Prevent parent/child listeners from triggering each other recursively.
      final boolean[] updatingChildren = {false};
      final boolean[] updatingParentFromChild = {false};

      // Parent selection updates all children.
      checkbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
        if (updatingParentFromChild[0]) {
          return;
        }

        toggleCheckedTopic(selectedTopics, id, isChecked, unsubscribeCheckbox, childTopicIds);

        if (hasChildren) {
          childLayout.setVisibility(isChecked ? View.VISIBLE : View.GONE);

          updatingChildren[0] = true;
          try {
            for (int childIndex = 0; childIndex < childCheckboxes.size(); childIndex++) {
              CheckBox childCheckbox = childCheckboxes.get(childIndex);
              if (childCheckbox.isChecked() != isChecked) {
                childCheckbox.setChecked(isChecked);
              }
              // Child listeners return while updatingChildren is set, so the saved set
              // has to follow the parent state here or a later save drops the children.
              String childId = childTopicIdList.get(childIndex);
              if (isChecked) {
                selectedTopics.add(childId);
              } else {
                selectedTopics.remove(childId);
              }
            }
          } finally {
            updatingChildren[0] = false;
          }

          // toggleCheckedTopic refreshed the buttons before the children changed.
          if (topicBulkActionsUpdater != null) {
            topicBulkActionsUpdater.run();
          }
        }
      });

      // Child selection selects the parent.
      // Deselecting a child does not change the parent's checked state.
      for (int i = 0; i < childCheckboxes.size(); i++) {
        final CheckBox childCheckbox = childCheckboxes.get(i);
        final String childId = childTopicIdList.get(i);

        childCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
          if (updatingChildren[0]) {
            return;
          }

          toggleCheckedTopic(
                  selectedTopics, childId, isChecked, unsubscribeCheckbox, null);

          if (isChecked && !checkbox.isChecked()) {
            updatingParentFromChild[0] = true;
            try {
              checkbox.setChecked(true);
            } finally {
              updatingParentFromChild[0] = false;
            }

            // Parent listener returns while updatingParentFromChild is set, so record the parent here.
            selectedTopics.add(id);
            if (topicBulkActionsUpdater != null) {
              topicBulkActionsUpdater.run();
            }
          }
        });
      }

      childLayout.setVisibility(checkbox.isChecked() ? View.VISIBLE : View.GONE);

      if (hasChildren) {
        parentLayout.addView(childLayout);
      }
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error while setting up child topics checkboxes.", e);
    }
  }

  private void updateTopicLastCheckedTime() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    sharedPreferences.edit()
        .putInt(CleverPushPreferences.TOPIC_LAST_CHECKED, (int) (System.currentTimeMillis() / 1000L)).apply();
  }

  private String getTopicCheckboxText(JSONObject topic) {
    int oneHour = 60 * 60;
    int topicLastChecked = getTopicLastChecked();
    String displayName = ChannelTopic.resolveLocalizedDisplayName(topic);
    try {
      SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault());
      simpleDateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
      Date date = simpleDateFormat.parse(topic.optString("createdAt"));
      int topicCreatedAt = (int) (date.getTime() / 1000);
      if (this.isSubscribed() && topicsDialogShowWhenNewAdded && topicLastChecked > 0 && topicCreatedAt + oneHour > topicLastChecked) {
        return displayName + " ●";
      } else {
        return displayName;
      }
    } catch (Exception e) {
      return displayName;
    }
  }

  private void showTopicDialogOnNewAdded() {
    this.getChannelConfig(channelConfig -> {
      if (channelConfig == null) {
        return;
      }
      JSONArray channelTopics = channelConfig.optJSONArray("channelTopics");
      topicsDialogShowWhenNewAdded = channelConfig.optBoolean("topicsDialogShowWhenNewAdded");
      if (topicsDialogShowWhenNewAdded && hasNewTopicAfterOneHour(channelTopics)) {
        showTopicsDialog();
        updateLastAutoShowedTime();
      } else {
        showPendingTopicsDialog();
      }
    });
  }

  private boolean hasNewTopicAfterOneHour(JSONArray channelTopics) {
    int oneHour = 60 * 60;
    int currentSec = (int) (System.currentTimeMillis() / 1000);
    int secondsAfterLastUpdate = currentSec - getLastAutoShowedTime();
    return isNewTopicAdded(channelTopics) && (getLastAutoShowedTime() == 0 || secondsAfterLastUpdate > oneHour);
  }

  private boolean isNewTopicAdded(JSONArray channelTopics) {
    for (int i = 0; i < channelTopics.length(); i++) {
      JSONObject topic = null;
      try {
        topic = channelTopics.getJSONObject(i);
      } catch (JSONException exception) {
        Logger.e(LOG_TAG, "Error while getting topic at index " + i, exception);
      }
      if (topic != null) {
        int oneHour = 60 * 60;
        int topicLastChecked = getTopicLastChecked();
        try {
          SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault());
          simpleDateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
          Date date = simpleDateFormat.parse(topic.optString("createdAt"));
          int topicCreatedAt = (int) (date.getTime() / 1000);
          if (topicCreatedAt + oneHour > topicLastChecked) {
            return true;
          }
        } catch (Exception e) {
          Date date = new Date();
          int topicCreatedAt = (int) (date.getTime() / 1000);
          if (topicCreatedAt + oneHour > topicLastChecked) {
            return true;
          }
        }
      } else {
        Logger.e(LOG_TAG, "isNewTopicAdded: Topic is null at index " + i);
      }
    }
    return false;
  }

  private int getTopicLastChecked() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    return sharedPreferences.getInt(CleverPushPreferences.TOPIC_LAST_CHECKED, 0);
  }

  private int getLastAutoShowedTime() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    return sharedPreferences.getInt(CleverPushPreferences.LAST_TIME_AUTO_SHOWED, 0);
  }

  private void updateLastAutoShowedTime() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    sharedPreferences.edit()
        .putInt(CleverPushPreferences.LAST_TIME_AUTO_SHOWED, (int) (System.currentTimeMillis() / 1000L)).apply();
  }

  public boolean areNotificationsEnabled() {
    try {
      return NotificationManagerCompat.from(CleverPush.context).areNotificationsEnabled();
    } catch (Exception ignored) {
    }
    return true;
  }

  public void setApiEndpoint(String apiEndpoint) {
    CleverPushHttpClient.BASE_URL = apiEndpoint;
  }

  static void setAppContext(Context newAppContext) {
    context = newAppContext.getApplicationContext();
  }

  public void setBrandingColor(int color) {
    brandingColor = color;
  }

  public int getBrandingColor() {
    return brandingColor;
  }

  public void setChatUrlOpenedListener(ChatUrlOpenedListener listener) {
    chatUrlOpenedListener = listener;
  }

  public ChatUrlOpenedListener getChatUrlOpenedListener() {
    return chatUrlOpenedListener;
  }

  public void setChatSubscribeListener(ChatSubscribeListener listener) {
    chatSubscribeListener = listener;
  }

  public ChatSubscribeListener getChatSubscribeListener() {
    return chatSubscribeListener;
  }

  public void setTopicsChangedListener(TopicsChangedListener listener) {
    topicsChangedListener = listener;
  }

  public void setAppBannerShownListener(AppBannerShownListener listener) {
    appBannerShownListener = listener;
  }

  public AppBannerShownListener getAppBannerShownListener() {
    return appBannerShownListener;
  }

  public void setAppBannerOpenedListener(AppBannerOpenedListener listener) {
    appBannerOpenedListener = listener;
  }

  public AppBannerOpenedListener getAppBannerOpenedListener() {
    return appBannerOpenedListener;
  }

  public TopicsChangedListener getTopicsChangedListener() {
    return topicsChangedListener;
  }

  public void setAutoClearBadge(boolean autoClearBadge) {
    this.autoClearBadge = autoClearBadge;
  }

  public void setAppBannerDraftsEnabled(boolean isShowDraft) {
    this.isShowDraft = isShowDraft;
  }

  public boolean getAutoClearBadge() {
    return this.autoClearBadge;
  }

  public void setIncrementBadge(boolean incrementBadge) {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    sharedPreferences.edit().putBoolean(CleverPushPreferences.INCREMENT_BADGE, incrementBadge).apply();
  }

  public boolean getIncrementBadge() {
    if (getContext() == null) return false;
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    return sharedPreferences.getBoolean(CleverPushPreferences.INCREMENT_BADGE, false);
  }

  public boolean notificationOpenShouldStartActivity() {
    return !MetaDataUtils.getManifestMetaBoolean(getContext(), "com.cleverpush.notification_open_activity_disabled");
  }

  public int getDefaultNotificationIcon() {
    return MetaDataUtils.getManifestMetaResourceId(getContext(), "com.cleverpush.default_notification_icon");
  }

  public int getDefaultNotificationColor() {
    return MetaDataUtils.getManifestMetaResourceId(getContext(), "com.cleverpush.default_notification_color");
  }

  public void setIgnoreDisabledNotificationPermission(boolean ignore) {
    this.ignoreDisabledNotificationPermission = ignore;
  }

  public void enableDevelopmentMode() {
    Logger.w(LOG_TAG, "CleverPush SDK is running in development mode. Only use this for testing!");
    this.developmentMode = true;
  }

  public boolean isDevelopmentModeEnabled() {
    return this.developmentMode;
  }

  public void disableNightModeAdaption() {
    this.disableNightModeAdaption = true;
  }

  public boolean isNightModeAdaptionDisabled() {
    return this.disableNightModeAdaption;
  }

  public void setKeepTargetingDataOnUnsubscribe(boolean keepData) {
    this.keepTargetingDataOnUnsubscribe = keepData;
  }

  public void clearSubscriptionData() {
    try {
      subscriptionId = null;
      isSessionStartCalled = false;
      confirmAlertShown = false;
      SharedPreferences sharedPreferences = getSharedPreferences(getContext());
      SharedPreferences.Editor editor = sharedPreferences.edit();
      editor.remove(CleverPushPreferences.SUBSCRIPTION_ID);
      editor.remove(CleverPushPreferences.SUBSCRIPTION_LAST_SYNC);
      editor.remove(CleverPushPreferences.SUBSCRIPTION_APP_VERSION);
      editor.remove(CleverPushPreferences.SUBSCRIPTION_CREATED_AT);
      if (!this.keepTargetingDataOnUnsubscribe) {
        editor.remove(CleverPushPreferences.SUBSCRIPTION_TOPICS);
        editor.remove(CleverPushPreferences.SUBSCRIPTION_TOPICS_VERSION);
        editor.remove(CleverPushPreferences.SUBSCRIPTION_TAGS);
        editor.remove(CleverPushPreferences.SUBSCRIPTION_ATTRIBUTES);
        editor.remove(CleverPushPreferences.SUBSCRIPTION_PIANO_SEGMENTS);
      }
      editor.apply();
      TriggeredEvent triggeredEvent = new TriggeredEvent(Constants.CLEVERPUSH_APP_BANNER_UNSUBSCRIBE_EVENT, null);
      CleverPush.getInstance(CleverPush.context).getAppBannerModule().triggerEvent(triggeredEvent);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while clearing subscription data. " + e.getMessage(), e);
    }
  }

  public boolean isAppBannersDisabled() {
    appBannersDisabled =
        getSharedPreferences(getContext()).getBoolean(CleverPushPreferences.APP_BANNERS_DISABLED, false);
    return appBannersDisabled;
  }

  private void saveAppBannersDisabled() {
    SharedPreferences sharedPreferences = getSharedPreferences(CleverPush.context);
    SharedPreferences.Editor editor = sharedPreferences.edit();
    editor.remove(CleverPushPreferences.APP_BANNERS_DISABLED).apply();
    editor.putBoolean(CleverPushPreferences.APP_BANNERS_DISABLED, appBannersDisabled);
    editor.apply();
  }

  public void enableAppBanners() {
    appBannersDisabled = false;
    this.saveAppBannersDisabled();
    if (appBannerModule == null) {
      return;
    }
    appBannerModule.enableBanners();
  }

  public void disableAppBanners() {
    appBannersDisabled = true;
    this.saveAppBannersDisabled();
    if (appBannerModule == null) {
      return;
    }
    appBannerModule.disableBanners();
  }

  public void setAppBannerTrackingEnabled(boolean trackingEnabled) {
    if (appBannerModule == null) {
      pendingAppBannerTrackingEnabled = trackingEnabled;
      return;
    }
    appBannerModule.setTrackingEnabled(trackingEnabled);
  }

  public boolean isChannelIdChanged(String storedChannelId, String storedSubscriptionId) {
    return storedSubscriptionId != null && storedChannelId != null && !this.channelId.equals(storedChannelId);
  }

  public String getChannelId(Context context) {
    return getSharedPreferences(context).getString(CleverPushPreferences.CHANNEL_ID, null);
  }

  public String getSubscriptionId(Context context) {
    try {
      return getSharedPreferences(context).getString(CleverPushPreferences.SUBSCRIPTION_ID, null);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while retrieving subscription ID", e);
      return null;
    }
  }

  public SharedPreferences getSharedPreferences(Context context) {
    SharedPreferences sharedPreferences = context.getSharedPreferences(SharedPreferencesManager.SDK_PREFERENCES_NAME, Context.MODE_PRIVATE);
    return sharedPreferences;
  }

  public void addOrUpdateChannelId(Context context, String channelId) {
    getSharedPreferences(context).edit().putString(CleverPushPreferences.CHANNEL_ID, channelId).apply();
  }

  public void setInitialized(boolean initialized) {
    this.initialized = initialized;
  }

  public static CleverPush getInstance(Context context) {
    if (context == null) {
      throw new NullPointerException();
    }
    if (instance == null) {
      instance = new CleverPush(context);
    }
    return instance;
  }

  public static CleverPush getInstance(Context context, boolean isNullAllowed) {
    if (!isNullAllowed) {
      if (context == null) {
        throw new NullPointerException();
      }
    }

    if (instance == null) {
      instance = new CleverPush(context);
    }
    return instance;
  }

  public Context getContext() {
    return CleverPush.context;
  }

  public Collection<NotificationOpenedResult> getUnprocessedOpenedNotifications() {
    return unprocessedOpenedNotifications;
  }

  public void setChannelId(String channelId) {
    this.channelId = channelId;
  }

  public AppBannerModule getAppBannerModule() {
    String channelId = this.channelId;
    if (channelId == null) {
      channelId = getSharedPreferences(getContext()).getString(CleverPushPreferences.CHANNEL_ID, null);
    }

    return AppBannerModule.init(channelId, this.isShowDraft, getSharedPreferences(getContext()),
        getSharedPreferences(getContext()).edit());
  }

  public Activity getCurrentActivity() {
    if (this.customActivity != null) {
      return this.customActivity;
    }

    return ActivityLifecycleListener.currentActivity;
  }

  /**
   * Forward {@link Activity#onNewIntent(Intent)} so a reused raw {@link Activity}
   * attributes the new deep link on later {@code trackEvent} calls.
   * Not required for AppCompatActivity / ComponentActivity hosts.
   */
  public void onNewIntent(Activity activity, Intent intent) {
    DeepLinkTracker.captureFromNewIntent(activity, intent);
  }

  /**
   * Report a deep link that was handled inside your app. Used for App Banners with the
   * "Open only if opened via one of the following deep links" filter.
   * <p>
   * Deep links declared in your AndroidManifest (VIEW + BROWSABLE intent-filter) are detected
   * automatically. Call this only for deep links that are not delivered that way
   * (e.g. link SDKs, custom in-app routing).
   */
  public void handleDeepLink(String url) {
    DeepLinkTracker.handleDeepLink(getContext(), url);
  }

  /**
   * @see #handleDeepLink(String)
   */
  public void handleDeepLink(Uri uri) {
    if (uri != null) {
      DeepLinkTracker.handleDeepLink(getContext(), uri.toString());
    }
  }

  /**
   * @see #handleDeepLink(String)
   */
  public void handleDeepLink(Intent intent) {
    DeepLinkTracker.handleDeepLink(getContext(), intent);
  }

  public Context getCurrentContext() {
    if (getCurrentActivity() != null) {
      return getCurrentActivity();
    } else if (context != null) {
      return context;
    }
    Logger.e(LOG_TAG, "Current context is null.");
    return null;
  }

  public void resetInitSessionCalled() {
    if (this.appBannerModule != null) {
      this.appBannerModule.isInitSessionCalled = false;
    }
  }

  public boolean isPendingInitFeaturesCall() {
    return pendingInitFeaturesCall;
  }

  public boolean isPendingRequestLocationPermissionCall() {
    return pendingRequestLocationPermissionCall;
  }

  public long getSessionStartedTimestamp() {
    return sessionStartedTimestamp;
  }

  public int getSessionVisits() {
    return sessionVisits;
  }

  public SubscribedListener getSubscribedListener() {
    return this.subscribedListener;
  }

  public boolean isSubscriptionInProgress() {
    return this.subscriptionInProgress;
  }

  public boolean isTrackingConsentRequired() {
    return trackingConsentRequired;
  }

  public boolean hasTrackingConsent() {
    return hasTrackingConsent;
  }

  public boolean hasTrackingConsentCalled() {
    return hasTrackingConsentCalled;
  }

  public Collection<TrackingConsentListener> getTrackingConsentListeners() {
    return trackingConsentListeners;
  }

  public boolean isSubscribeConsentRequired() {
    return subscribeConsentRequired;
  }

  public boolean hasSubscribeConsent() {
    return hasSubscribeConsent;
  }

  public boolean hasSubscribeConsentCalled() {
    return hasSubscribeConsentCalled;
  }

  public Collection<SubscribeConsentListener> getSubscribeConsentListeners() {
    return subscribeConsentListeners;
  }

  public List<TriggeredEvent> getPendingAppBannerEvents() {
    return pendingAppBannerEvents;
  }

  public boolean isConfirmAlertShown() {
    return confirmAlertShown;
  }

  public boolean isShowingTopicsDialog() {
    return showingTopicsDialog;
  }

  public Handler getHandler() {
    return new Handler();
  }

  private String getPendingShowAppBannerId() {
    return pendingShowAppBannerId;
  }

  public String getCurrentPageUrl() {
    return currentPageUrl;
  }

  public ArrayList<PageView> getPendingPageViews() {
    return pendingPageViews;
  }

  public static boolean isSubscribeForTopicsDialog() {
    return isSubscribeForTopicsDialog;
  }

  public static void setIsSubscribeForTopicsDialog(boolean isSubscribeForTopicsDialog) {
    CleverPush.isSubscribeForTopicsDialog = isSubscribeForTopicsDialog;
  }

  public static boolean isNotificationClickInProgress() {
    return notificationClickInProgress;
  }

  public void setNotificationClickInProgress(boolean notificationClickInProgress) {
    CleverPush.notificationClickInProgress = notificationClickInProgress;
  }

  /**
   * Clears the SDK singleton when no notification-open flow is running.
   *
   * @return true if the instance was removed; false if there was nothing to remove or a click is in progress.
   */
  public static boolean removeInstance() {
    if (instance == null) {
      return false;
    }
    if (isNotificationClickInProgress()) {
      return false;
    }
    instance = null;
    return true;
  }

  public void setInitializeListener(InitializeListener initializeListener) {
    this.initializeListener = initializeListener;
    fireInitializeListener();
  }

  public void fireInitializeListener() {
    if (initializeListener != null) {
      initializeListener.onInitialized();
    }
  }

  public NotificationOpenedListenerBase getNotificationOpenedListener() {
    return notificationOpenedListener;
  }

  public void setNotificationStyle(NotificationStyle style) {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    SharedPreferences.Editor editor = sharedPreferences.edit();
    editor.putString(CleverPushPreferences.NOTIFICATION_STYLE, style.getCode());
    editor.apply();
  }

  public void setGroupNotificationSoundMode(GroupNotificationSoundMode mode) {
    if (getContext() == null) {
      Logger.w(LOG_TAG, "setGroupNotificationSoundMode: context is null");
      return;
    }
    if (mode == null) {
      mode = GroupNotificationSoundMode.ALL_NOTIFICATIONS;
    }
    if (mode == GroupNotificationSoundMode.FIRST_IN_GROUP_ONLY
        && Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
      Logger.w(LOG_TAG, "setGroupNotificationSoundMode: FIRST_IN_GROUP_ONLY requires Android 6.0 (API 23) "
          + "or higher. The mode will be ignored on this device and ALL_NOTIFICATIONS will be applied.");
    }
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    SharedPreferences.Editor editor = sharedPreferences.edit();
    editor.putString(CleverPushPreferences.GROUP_NOTIFICATION_SOUND_MODE, mode.getCode());
    editor.apply();
  }

  public GroupNotificationSoundMode getGroupNotificationSoundMode() {
    if (getContext() == null) {
      return GroupNotificationSoundMode.ALL_NOTIFICATIONS;
    }
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    String code = sharedPreferences.getString(CleverPushPreferences.GROUP_NOTIFICATION_SOUND_MODE, null);
    GroupNotificationSoundMode mode = code != null ? GroupNotificationSoundMode.lookupByCode(code) : null;
    return mode != null ? mode : GroupNotificationSoundMode.ALL_NOTIFICATIONS;
  }

  public void setUpNotificationCategoryGroups() {
    getChannelConfig(config -> {
      if (config == null) {
        return;
      }
      NotificationCategorySetUp.setNotificationCategoryFromChannelConfig(getContext(), config);
    });
  }

  public ActivityLifecycleListener getActivityLifecycleListener() {
    return ActivityLifecycleListener.getInstance();
  }

  public void getAppBanners(AppBannersListener listener, String channelId) {
    AppBannerModule appBannerModule = getAppBannerModule();
    appBannerModule.getBannerList(listener, channelId);
  }

  public void getAppBannersByGroup(AppBannersListener appBannersListener, String group) {
    if (appBannersListener == null) {
      return;
    }

    AppBannerModule appBannerModule = getAppBannerModule();
    appBannerModule.getBannerListByGroup(appBannersListener, this.channelId, group);
  }

  public boolean isAppOpen() {
    return this.isAppOpen;
  }

  public void setCustomActivity(Activity customActivity) {
    this.customActivity = customActivity;
  }

  public Activity getCustomActivity() {
    return this.customActivity;
  }

  public void setLogListener(LogListener logListener) {
    Logger.setLogListener(logListener);
  }

  public long getNotificationOpenedActivityDestroyedAt() {
    return notificationOpenedActivityDestroyedAt;
  }

  public void setNotificationOpenedActivityDestroyedAt(long notificationOpenedActivityDestroyedAt) {
    this.notificationOpenedActivityDestroyedAt = notificationOpenedActivityDestroyedAt;
  }

  public String getAuthorizerToken() {
    return authorizerToken;
  }

  /**
   * Sets an authorization token for API calls.
   *
   * @param authorizerToken The authorization token to be set.
   */
  public void setAuthorizerToken(String authorizerToken) {
    this.authorizerToken = authorizerToken;
  }

  public boolean isSubscriptionChanged() {
    return isSubscriptionChanged;
  }

  public void setSubscriptionChanged(boolean subscriptionChanged) {
    isSubscriptionChanged = subscriptionChanged;
  }

  /**
   * This method used for TCF2 CMP
   * If get consent 1 in IABTCF_VendorConsents at position 1139 then perform subscribe or tracking according to IabTcfMode
   */
  protected void setTCF() {
    try {
      IabTcfMode mode = getIabTcfMode();
      setTrackingConsentRequired(mode == IabTcfMode.TRACKING_WAIT_FOR_CONSENT);
      setSubscribeConsentRequired(mode == IabTcfMode.SUBSCRIBE_WAIT_FOR_CONSENT);

      Context mContext = context.getApplicationContext();
      SharedPreferences mPreferences = SharedPreferencesManager.getDefaultSharedPreferences(CleverPush.context);

      SharedPreferencesLiveData mSharedPreferencesLiveData = new SharedPreferencesLiveData(mPreferences, IABTCF_VendorConsents);

      mSharedPreferencesLiveData.observeForever(new Observer<String>() {
        @Override
        public void onChanged(String vendorConsents) {
          applyTcfVendorConsents(vendorConsents);
        }
      });
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in setTCF", e);
    }
  }

  /**
   * Sets the IAB TCF mode for handling tracking or subscription based on consent status.
   * Possible modes: SUBSCRIBE_WAIT_FOR_CONSENT, TRACKING_WAIT_FOR_CONSENT, DISABLED.
   *
   * @param mode The IAB TCF mode to be set.
   */
  public void setIabTcfMode(IabTcfMode mode) {
    this.iabTcfMode = mode;
    if (mode == null || mode == IabTcfMode.DISABLED) {
      setTrackingConsentRequired(false);
      setSubscribeConsentRequired(false);
      releaseTrackingConsentQueue();
      releaseSubscribeConsentQueue();
      return;
    }

    boolean trackingRequired = mode == IabTcfMode.TRACKING_WAIT_FOR_CONSENT;
    boolean subscribeRequired = mode == IabTcfMode.SUBSCRIBE_WAIT_FOR_CONSENT;
    setTrackingConsentRequired(trackingRequired);
    setSubscribeConsentRequired(subscribeRequired);
    if (!trackingRequired) {
      releaseTrackingConsentQueue();
    }
    if (!subscribeRequired) {
      releaseSubscribeConsentQueue();
    }
    applyStoredTcfConsent();
  }

  private void applyStoredTcfConsent() {
    Context prefsContext = CleverPush.context != null ? CleverPush.context : context;
    if (prefsContext == null) {
      return;
    }
    try {
      SharedPreferences prefs = SharedPreferencesManager.getDefaultSharedPreferences(prefsContext);
      applyTcfVendorConsents(prefs.getString(IABTCF_VendorConsents, null));
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error in setTCF", e);
    }
  }

  /**
   * A missing or too-short vendor string is treated as no consent while a wait mode is active.
   */
  private void applyTcfVendorConsents(String vendorConsents) {
    try {
      IabTcfMode currentMode = getIabTcfMode();
      if (currentMode == null || currentMode == IabTcfMode.DISABLED) {
        return;
      }

      boolean hasConsent = false;
      if (vendorConsents != null && !vendorConsents.isEmpty()) {
        if (vendorConsents.length() > IABTCF_VendorConsent_POSITION - 1) {
          // charAt uses zero-based indexing, so the 1139th character is at index 1138.
          hasConsent = vendorConsents.charAt(IABTCF_VendorConsent_POSITION - 1) == '1';
          if (!hasConsent) {
            Logger.d(LOG_TAG, "setTCF Vendor does not have consent");
          }
        } else {
          Logger.d(LOG_TAG, "setTCF Vendor consents string is too short to get character at index " + IABTCF_VendorConsent_POSITION + ".");
        }
      }

      if (currentMode == IabTcfMode.TRACKING_WAIT_FOR_CONSENT) {
        setTrackingConsent(hasConsent);
      }
      if (currentMode == IabTcfMode.SUBSCRIBE_WAIT_FOR_CONSENT) {
        setSubscribeConsent(hasConsent);
      }
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error processing VendorConsents for IABTCF", e);
    }
  }

  private void releaseTrackingConsentQueue() {
    Collection<TrackingConsentListener> pending = new ArrayList<>(trackingConsentListeners);
    trackingConsentListeners = new ArrayList<>();
    for (TrackingConsentListener listener : pending) {
      listener.ready();
    }
  }

  private void releaseSubscribeConsentQueue() {
    Collection<SubscribeConsentListener> pending = new ArrayList<>(subscribeConsentListeners);
    subscribeConsentListeners = new ArrayList<>();
    for (SubscribeConsentListener listener : pending) {
      listener.ready();
    }
  }

  protected IabTcfMode getIabTcfMode() {
    return iabTcfMode;
  }

  private int getLocalTrackEventRetentionDays() {
    return trackEventRetentionDays;
  }

  /**
   * Sets the retention period (in days) for local tracking event data.
   * Default is 90 days; data older than this period is deleted from the database.
   *
   * @param trackEventRetentionDays Number of days to retain local tracking event data.
   */
  public void setLocalTrackEventRetentionDays(int trackEventRetentionDays) {
    this.trackEventRetentionDays = trackEventRetentionDays;
  }

  /**
   * Retrieves the current date and time in the format "yyyy-MM-dd HH:mm:ss".
   *
   * @return The current date and time as a formatted string.
   */
  public String getCurrentDateTime() {
    try {
      Date time = Calendar.getInstance().getTime();
      SimpleDateFormat outputFmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      return outputFmt.format(time);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error while getting current date and time", e);
      return "";
    }
  }

  /**
   * Deletes data from the database based on the configured retention days.
   * Retention days are obtained from the result of getLocalTrackEventRetentionDays().
   */
  private void deleteDataBasedOnRetentionDays() {
    databaseExecutor.execute(() -> {
      try {
        int retentionDays = getLocalTrackEventRetentionDays();
        Logger.d(LOG_TAG, "Retention days: " + retentionDays);
        DatabaseClient.getInstance(CleverPush.context)
                .getAppDatabase()
                .trackEventDao()
                .deleteDataBasedOnRetentionDays(retentionDays);
        Logger.d(LOG_TAG, "Successfully deleted old track event data.");
      } catch (Exception e) {
        Logger.e(LOG_TAG,
                "Error while deleting data based on retention days", e);
      }
    });
  }

  private boolean isAutoResubscribe() {
    return autoResubscribe;
  }

  /**
   * Sets the auto-resubscribe flag, indicating whether the application should automatically attempt
   * to resubscribe when notification permission is granted, and the subscriptionId is null.
   *
   * @param autoResubscribe True to enable auto-resubscribe, False to disable it.
   */
  public void setAutoResubscribe(boolean autoResubscribe) {
    this.autoResubscribe = autoResubscribe;
  }

  private boolean shouldAutoRequestNotificationPermission() {
    return autoRequestNotificationPermission;
  }

  /**
   * Sets the autoRequestNotificationPermission flag, determining whether the application should automatically
   * request notification permission when subscribing. If set to false, the notification permission dialog
   * will not be displayed if permission is not given during the subscription process.
   *
   * @param autoRequestNotificationPermission True to automatically request notification permission during subscribe,
   *                                           False to disable automatic notification permission requests.
   */
  public void setAutoRequestNotificationPermission(boolean autoRequestNotificationPermission) {
    this.autoRequestNotificationPermission = autoRequestNotificationPermission;
  }

  public int getBadgeCount() {
    return BadgeHelper.getBadgeCount(CleverPush.context);
  }

  public void setBadgeCount(int badgeCount) {
    BadgeHelper.updateCount(badgeCount, context);
  }

  /**
   * Method to check if the lastClickedNotificationTime is within 24 hours of current date and time
   * */
  private boolean isWithin24Hours(String lastClickedNotificationTime) {
    if (lastClickedNotificationTime == null || lastClickedNotificationTime.isEmpty()) {
      return false;
    }
    try {
      SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
      Date lastClickedTime = sdf.parse(lastClickedNotificationTime);
      Date currentTime = Calendar.getInstance().getTime();
      long diffInMilliseconds = Math.abs(currentTime.getTime() - lastClickedTime.getTime());
      long diffInHours = diffInMilliseconds / (60 * 60 * 1000);
      return diffInHours < 24;
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Error parsing date", e);
      return false;
    }
  }

  public boolean isCustomNotificationActivityEnabled() {
    return customNotificationActivityEnabled;
  }

  public void setCustomNotificationActivityEnabled(boolean customNotificationActivityEnabled) {
    this.customNotificationActivityEnabled = customNotificationActivityEnabled;
  }

  public int getAppBannerPerDay() {
    return appBannerPerDay;
  }

  public void setAppBannerPerDay(int appBannerPerDay) {
    this.appBannerPerDay = appBannerPerDay;
  }

  public int getAppBannerPerSession() {
    return appBannerPerSession;
  }

  public void setAppBannerPerSession(int appBannerPerSession) {
    this.appBannerPerSession = appBannerPerSession;
  }

  public void trackInboxNotificationClick(String notificationId) {
    String channelId = getChannelId(context);
    if (channelId == null || channelId.isEmpty()) {
      Logger.w(LOG_TAG, "Channel ID is null. Skipping InboxView notification click tracking.");
      return;
    }

    if (notificationId == null || notificationId.isEmpty()) {
      Logger.w(LOG_TAG, "notificationId ID is null. Skipping InboxView notification click tracking.");
      return;
    }

    JSONObject jsonBody = new JSONObject();
    try {
      jsonBody.put("channelId", channelId);
      jsonBody.put("notificationId", notificationId);
    } catch (JSONException e) {
      Logger.e(LOG_TAG, "Error creating JSON for InboxView notification click tracking request.", e);
      return;
    }

    String inboxViewClickPath = "/channel/" + channelId + "/panel/clicked";
    CleverPushHttpClient.postWithRetry(inboxViewClickPath, jsonBody, new CleverPushHttpClient.ResponseHandler() {
      @Override
      public void onSuccess(String response) {
        Logger.d(LOG_TAG, "Successfully tracked InboxView notification click");
      }

      @Override
      public void onFailure(int statusCode, String response, Throwable throwable) {
        Logger.e(LOG_TAG, "Failed to track InboxView notification click." +
                "\nStatus code: " + statusCode +
                "\nResponse: " + response +
                (throwable != null ? ("\nError: " + throwable.getMessage()) : ""));
      }
    });
  }

  public void setNotificationRead(Boolean read, String notificationId) {
    SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(CleverPush.context);
    SharedPreferences.Editor editor = sharedPreferences.edit();
    String preferencesString = sharedPreferences.getString(CleverPushPreferences.INBOX_VIEW_NOTIFICATION_OPENED, "");

    if (read) {
      if (preferencesString.isEmpty()) {
        editor.putString(CleverPushPreferences.INBOX_VIEW_NOTIFICATION_OPENED, notificationId).apply();
      } else {
        if (!preferencesString.contains(notificationId)) {
          editor.putString(CleverPushPreferences.INBOX_VIEW_NOTIFICATION_OPENED, preferencesString + "," + notificationId).apply();
        }
      }
    } else {
      if (!preferencesString.isEmpty() && preferencesString.contains(notificationId)) {
        List<String> ids = new ArrayList<>(Arrays.asList(preferencesString.split(",")));
        ids.remove(notificationId);
        String updatedString = String.join(",", ids);
        editor.putString(CleverPushPreferences.INBOX_VIEW_NOTIFICATION_OPENED, updatedString).apply();
      }
    }
  }

  public Boolean getNotificationRead(String notificationId) {
    SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(CleverPush.context);
    String openStoriesString = sharedPreferences.getString(CleverPushPreferences.INBOX_VIEW_NOTIFICATION_OPENED, "");

    if (!openStoriesString.isEmpty()) {
      return openStoriesString.contains(notificationId);
    } else {
      return false;
    }
  }

  public void markSubscriptionAsTest() {
    setSubscriptionTestStatus(null, true);
  }

  public void markSubscriptionAsTest(CompletionFailureListener listener) {
    setSubscriptionTestStatus(listener, true);
  }

  public void unmarkSubscriptionAsTest() {
    setSubscriptionTestStatus(null, false);
  }

  public void unmarkSubscriptionAsTest(CompletionFailureListener listener) {
    setSubscriptionTestStatus(listener, false);
  }

  private void setSubscriptionTestStatus(CompletionFailureListener listener, boolean isTest) {
    try {
      String channelId = getChannelId(context);
      if (isChannelIdInvalid(channelId, "markSubscriptionAsTest")) {
        notifyCompletionFailure(listener, "Channel ID is null or empty.");
        return;
      }

      String subscriptionId = getSubscriptionId(getContext());
      if (subscriptionId == null || subscriptionId.isEmpty()) {
        Logger.w(LOG_TAG, "markSubscriptionAsTest: There is no subscriptionId");
        notifyNoSubscriptionFailure(listener);
        return;
      }

      JSONObject jsonBody = new JSONObject();
      jsonBody.put("channelId", channelId);
      jsonBody.put("subscriptionId", subscriptionId);
      jsonBody.put("isTest", isTest);

      String markAsTestPath = "/subscription/mark-as-test";

      CleverPushHttpClient.ResponseHandler responseHandler =
              new MarkSubscriptionAsTestResponseHandler().getResponseHandler(listener);
      CleverPushHttpClient.postWithRetry(markAsTestPath,
              jsonBody,
              responseHandler);
    } catch (Exception e) {
      Logger.e(LOG_TAG, "markSubscriptionAsTest: Error while marking subscription as test", e);
      notifyCompletionFailure(listener, e);
    }
  }

  private boolean isChannelIdInvalid(String channelId, String methodName) {
    if (channelId == null || channelId.isEmpty()) {
      Logger.w(LOG_TAG, methodName + ": Channel ID is null or empty.");
      return true;
    }
    return false;
  }

  private void notifyNoSubscriptionFailure(CompletionFailureListener listener) {
    notifyCompletionFailure(listener, "There is no subscription for CleverPush SDK.");
  }

  private void notifyCompletionFailure(CompletionFailureListener listener, String message) {
    notifyCompletionFailure(listener, new Exception(message));
  }

  private void notifyCompletionFailure(CompletionFailureListener listener, Exception exception) {
    if (listener != null) {
      listener.onFailure(exception);
    }
  }

  public boolean isAppBannersNonBlocking() {
    return appBannersNonBlocking;
  }

  public void setAppBannersNonBlocking(boolean appBannersNonBlocking) {
    this.appBannersNonBlocking = appBannersNonBlocking;
  }

  public Set<String> getSubscriptionPianoSegments() {
    return getSharedPreferences(getContext()).getStringSet(CleverPushPreferences.SUBSCRIPTION_PIANO_SEGMENTS, new HashSet<>());
  }

  public void setPianoSegments(String[] segments) {
    SharedPreferences sharedPreferences = getSharedPreferences(getContext());
    SharedPreferences.Editor editor = sharedPreferences.edit();
    if (segments == null) {
      editor.remove(CleverPushPreferences.SUBSCRIPTION_PIANO_SEGMENTS);
    } else {
      editor.putStringSet(CleverPushPreferences.SUBSCRIPTION_PIANO_SEGMENTS, new HashSet<>(Arrays.asList(segments)));
    }
    editor.apply();
    this.trySubscriptionSync();
  }

  public void clearAllBannerDeliveryDates() {
    try {
      getSharedPreferences(getContext())
              .edit()
              .remove(CleverPushPreferences.APP_BANNER_DELIVERY_DATES)
              .apply();
    } catch (Exception e) {
      Logger.e(LOG_TAG, "Failed clearing banner delivery dates", e);
    }
  }

  public void clearBannerDeliveryDate(String bannerId) {
    if (bannerId == null || bannerId.isEmpty()) {
      return;
    }

    try {
      SharedPreferences preferences = getSharedPreferences(getContext());

      String data = preferences.getString(CleverPushPreferences.APP_BANNER_DELIVERY_DATES, "{}");

      JSONObject deliveryDates = new JSONObject(data);

      if (deliveryDates.has(bannerId)) {
        deliveryDates.remove(bannerId);

        preferences.edit()
                .putString(CleverPushPreferences.APP_BANNER_DELIVERY_DATES, deliveryDates.toString())
                .apply();
      }

    } catch (Exception e) {
      Logger.e(LOG_TAG, "Failed clearing banner delivery date for bannerId: " + bannerId, e);
    }
  }
}
