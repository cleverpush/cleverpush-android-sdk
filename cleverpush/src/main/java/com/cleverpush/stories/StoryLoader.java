package com.cleverpush.stories;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import com.cleverpush.ActivityLifecycleListener;
import com.cleverpush.CleverPush;
import com.cleverpush.CleverPushHttpClient;
import com.cleverpush.CleverPushPreferences;
import com.cleverpush.stories.models.CloseButtonPosition;
import com.cleverpush.stories.models.Story;
import com.cleverpush.stories.models.StoryListModel;
import com.cleverpush.stories.models.Widget;
import com.cleverpush.util.Logger;
import com.cleverpush.util.SharedPreferencesManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loader for story widgets that are used without a {@code StoryView}.
 *
 * <p>Fetches the story widget configuration, enriches the returned stories with their
 * unread/opened state from shared preferences (using the same logic as {@code StoryView}),
 * and caches the result. If {@code autoDisplayStory} is enabled in the widget configuration,
 * the first available story is opened directly in the story player.
 * This loader never renders the story widget itself; {@code StoryView} continues to use
 * its own {@code loadStory()} method for widget rendering.</p>
 */
public class StoryLoader {

  private static final String TAG = "CleverPush/StoryLoader";

  private static final Set<String> inFlightWidgetIds =
      Collections.newSetFromMap(new ConcurrentHashMap<>());
  private static volatile StoryListModel lastStoryListModel;
  private static volatile ArrayList<Story> lastStories = new ArrayList<>();
  private static volatile Widget lastWidget;

  /**
   * Loads the story widget configuration for the given widget ID.
   * If {@code autoDisplayStory} is enabled in the widget configuration,
   * opens the first available story directly in the story player.
   *
   * @param context Context used to load and display the story.
   * @param widgetId The ID of the story widget to load.
   * @param position The position of the close button in the story player.
   */
  public static void loadStory(Context context, String widgetId, CloseButtonPosition position) {
    if (context == null) {
      Logger.e(TAG, "Cannot load stories: context is null");
      return;
    }

    if (widgetId == null || widgetId.length() == 0) {
      Logger.i(TAG, "Cannot load stories: widgetId is null or empty");
      return;
    }

    if (!inFlightWidgetIds.add(widgetId)) {
      Logger.d(TAG, "Story loading is already in progress for widgetId: " + widgetId
          + ". Ignoring request.");
      return;
    }

    final int closeButtonPosition = position == CloseButtonPosition.RIGHT ? 1 : 0;

    final Context appContext = context.getApplicationContext() != null
        ? context.getApplicationContext() : context;

    String storyPath = "/story-widget/" + widgetId + "/config?platform=app";
    Logger.d(TAG, "Loading story: " + storyPath);

    CleverPush.getInstance(appContext).getActivityLifecycleListener().setActivityInitializedListener(() -> {
      CleverPushHttpClient.getWithRetry(storyPath,
          getResponseHandler(appContext, widgetId, closeButtonPosition));
    });
  }

  public static StoryListModel getLastStoryListModel() {
    return lastStoryListModel;
  }

  public static ArrayList<Story> getLastStories() {
    return new ArrayList<>(lastStories);
  }

  public static Widget getLastWidget() {
    return lastWidget;
  }

  /**
   * Opens the first available story directly in the story player if
   * {@code autoDisplayStory} is enabled in the widget configuration.
   * Does nothing if the widget configuration is unavailable or no valid story is available.
   *
   * @param context Context used to open the story player.
   * @param widgetId The ID of the story widget.
   * @param closeButtonPosition The position of the close button in the story player.
   */
  private static void autoDisplayStory(Context context, String widgetId, Widget widget,
                                       ArrayList<Story> stories, int closeButtonPosition) {
    if (widget == null || !widget.isAutoDisplayStory()) {
      return;
    }

    if (stories == null || stories.isEmpty() || stories.get(0) == null
        || stories.get(0).getId() == null || stories.get(0).getContent() == null) {
      Logger.d(TAG, "No valid story available for auto display.");
      return;
    }

    new Handler(Looper.getMainLooper()).post(() ->
        CleverPush.getInstance(context).getActivityLifecycleListener()
            .setActivityInitializedListener(() ->
                openStory(context, widgetId, widget, stories, closeButtonPosition)));
  }

  private static void openStory(Context context, String widgetId, Widget widget,
                                ArrayList<Story> stories, int closeButtonPosition) {
    try {
      Story story = stories.get(0);
      SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
      String openedStories =
          sharedPreferences.getString(CleverPushPreferences.APP_OPENED_STORIES, "");
      if (!openedStories.contains(story.getId())) {
        sharedPreferences.edit().putString(CleverPushPreferences.APP_OPENED_STORIES,
            openedStories.isEmpty() ? story.getId() : openedStories + "," + story.getId()).apply();
      }

      if (!widget.isGroupStoryCategories()) {
        story.setOpened(true);
      }

      StoryDetailActivity.launch(ActivityLifecycleListener.currentActivity, stories, 0, null,
          closeButtonPosition, 0, widgetId, 0, null);
    } catch (Exception e) {
      Logger.e(TAG, "Error while auto displaying story.", e);
    }
  }

  private static CleverPushHttpClient.ResponseHandler getResponseHandler(
      final Context context, final String widgetId, final int closeButtonPosition) {
    return new CleverPushHttpClient.ResponseHandler() {
      @Override
      public void onSuccess(String response) {
        inFlightWidgetIds.remove(widgetId);
        try {
          GsonBuilder gsonBuilder = new GsonBuilder();
          Gson gson = gsonBuilder.create();
          StoryListModel model = gson.fromJson(response, StoryListModel.class);
          if (model == null) {
            Logger.e(TAG, "Error in onSuccess of loading stories request: empty response model");
            return;
          }

          ArrayList<Story> stories = model.getStories() != null
              ? new ArrayList<>(model.getStories()) : new ArrayList<Story>();
          Widget widget = model.getWidget();

          if (widget == null || !widget.isAutoDisplayStory()) {
            Logger.i(TAG, "Auto display is disabled or widget configuration is missing.");
            return;
          }

          enrichStories(context, gson, stories, widget);

          if (widget.isGroupStoryCategories()) {
            syncUnreadStoryIds(context, stories);
          }

          lastStoryListModel = model;
          lastStories = stories;
          lastWidget = widget;

          Logger.d(TAG, "Loaded " + stories.size() + " stories");

          autoDisplayStory(context, widgetId, widget, stories, closeButtonPosition);
        } catch (Exception e) {
          Logger.e(TAG, "Error in onSuccess of loading stories request.", e);
        }
      }

      @Override
      public void onFailure(int statusCode, String response, Throwable throwable) {
        inFlightWidgetIds.remove(widgetId);
        if (throwable != null) {
          Logger.e(TAG, "Something went wrong when loading stories." +
              "\nStatus code: " + statusCode +
              "\nResponse: " + response +
              "\nError: " + throwable.getMessage()
          );
        } else {
          Logger.e(TAG, "Something went wrong when loading stories." +
              "\nStatus code: " + statusCode +
              "\nResponse: " + response
          );
        }
      }
    };
  }

  private static void enrichStories(Context context, Gson gson, ArrayList<Story> stories, Widget widget) {
    SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
    String storyOpenPreferences = sharedPreferences.getString(CleverPushPreferences.APP_OPENED_STORIES, "");

    boolean isGroupStoryCategories = widget != null && widget.isGroupStoryCategories();
    String storyUnreadCountGroupString = sharedPreferences.getString(CleverPushPreferences.STORIES_UNREAD_COUNT_GROUP, "");
    List<String> readStoryIds = Arrays.asList(storyUnreadCountGroupString.split(","));

    String preferencesString = sharedPreferences.getString(CleverPushPreferences.STORIES_UNREAD_COUNT, "");
    Map<String, Integer> existingMap = new HashMap<>();
    if (!preferencesString.isEmpty()) {
      Type type = new TypeToken<Map<String, Integer>>() {
      }.getType();
      Map<String, Integer> parsedMap = gson.fromJson(preferencesString, type);
      if (parsedMap != null) {
        existingMap = parsedMap;
      }
    }

    for (int i = 0; i < stories.size(); i++) {
      Story story = stories.get(i);
      if (story == null || story.getId() == null) {
        continue;
      }

      if (isGroupStoryCategories) {
        String[] storyIdArray = story.getId().split(",");
        story.setSubStoryCount(storyIdArray.length);

        int readCount = 0;
        boolean isOpened = !storyUnreadCountGroupString.isEmpty();
        for (String subStoryID : storyIdArray) {
          if (readStoryIds.contains(subStoryID)) {
            readCount++;
          } else {
            isOpened = false;
          }
        }

        story.setUnreadCount(storyIdArray.length - readCount);
        story.setOpened(isOpened);
      } else {
        if (story.getContent() != null && story.getContent().getPages() != null) {
          story.setSubStoryCount(story.getContent().getPages().size());
        }

        String storyId = story.getId();
        if (existingMap.containsKey(storyId)) {
          story.setUnreadCount(existingMap.get(storyId));
        } else if (story.getContent() != null && story.getContent().getPages() != null) {
          story.setUnreadCount(story.getContent().getPages().size());
        }

        story.setOpened(storyOpenPreferences.contains(storyId));
      }
    }
  }

  private static void syncUnreadStoryIds(Context context, ArrayList<Story> stories) {
    try {
      SharedPreferences sharedPreferences = SharedPreferencesManager.getSharedPreferences(context);
      SharedPreferences.Editor editor = sharedPreferences.edit();
      String storyUnreadCountString = sharedPreferences.getString(CleverPushPreferences.STORIES_UNREAD_COUNT_GROUP, "");

      if (!storyUnreadCountString.isEmpty()) {
        List<String> readStoryIds = Arrays.asList(storyUnreadCountString.split(","));

        StringBuilder updatedUnreadStoryIds = new StringBuilder();
        for (int i = 0; i < stories.size(); i++) {
          Story story = stories.get(i);
          if (story == null || story.getId() == null) {
            continue;
          }
          String[] storyIdArray = story.getId().split(",");

          for (String subStoryID : storyIdArray) {
            if (readStoryIds.contains(subStoryID)) {
              if (updatedUnreadStoryIds.length() == 0) {
                updatedUnreadStoryIds = new StringBuilder(subStoryID);
              } else {
                updatedUnreadStoryIds.append(",").append(subStoryID);
              }
            }
          }
        }

        editor.remove(CleverPushPreferences.STORIES_UNREAD_COUNT_GROUP);
        editor.apply();
        editor.putString(CleverPushPreferences.STORIES_UNREAD_COUNT_GROUP, String.valueOf(updatedUnreadStoryIds));
        editor.apply();
      }
    } catch (Exception e) {
      Logger.e(TAG, "Error while updating unread story IDs. " + e.getLocalizedMessage(), e);
    }
  }
}
