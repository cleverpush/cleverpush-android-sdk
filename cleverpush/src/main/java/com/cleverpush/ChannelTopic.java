package com.cleverpush;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;

import org.json.JSONObject;

public class ChannelTopic {
  private String id;
  private String name;
  private String parentTopicId;
  private Boolean defaultUnchecked;
  private String fcmBroadcastTopic;
  private String externalId;
  private Map<String, String> customData;
  private Boolean nameTranslationEnabled;
  private Map<String, String> nameTranslation;
  private String description;

  public ChannelTopic(String id, String name, String parentTopicId, Boolean defaultUnchecked, String fcmBroadcastTopic,
                      String externalId, Map<String, String> customData, Boolean nameTranslationEnabled,
                      Map<String, String> nameTranslation, String description) {
    this.id = id;
    this.name = name;
    this.parentTopicId = parentTopicId;
    this.defaultUnchecked = defaultUnchecked;
    this.fcmBroadcastTopic = fcmBroadcastTopic;
    this.externalId = externalId;
    this.customData = customData;
    this.nameTranslationEnabled = nameTranslationEnabled;
    this.nameTranslation = nameTranslation;
    this.description = description;
  }

  public String getId() {
    return id;
  }

  public String getParentTopicId() {
    return parentTopicId;
  }

  public String getName() {
    return name;
  }

  public Boolean getDefaultUnchecked() {
    return this.defaultUnchecked;
  }

  public String getFcmBroadcastTopic() {
    return this.fcmBroadcastTopic;
  }

  public String getExternalId() {
    return this.externalId;
  }

  public Map getCustomData() {
    return this.customData;
  }

  public String toString() {
    return this.getId();
  }

  public Boolean getNameTranslationEnabled() {
    return nameTranslationEnabled;
  }

  public Map<String, String> getNameTranslation() {
    return nameTranslation;
  }

  public String getDescription() {
    return description;
  }

  /**
   * Parses {@code description} from channel topic JSON, returning a trimmed
   * non-empty string or null.
   *
   * @param topicObject The channel topic JSON object.
   * @return The trimmed description or null if empty.
   */
  public static String parseDescription(JSONObject topicObject) {
    if (topicObject == null || topicObject.isNull("description")) {
      return null;
    }

    String raw = topicObject.optString("description", "");
    int start = 0;
    int end = raw.length();

    while (start < end) {
      int cp = raw.codePointAt(start);
      if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
        start += Character.charCount(cp);
      } else {
        break;
      }
    }

    while (end > start) {
      int cp = raw.codePointBefore(end);
      if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) {
        end -= Character.charCount(cp);
      } else {
        break;
      }
    }

    return start >= end ? null : raw.substring(start, end);
  }

  /**
   * Parses {@code nameTranslation} from channel topic JSON into a map, or returns null if absent or invalid.
   */
  public static Map<String, String> parseNameTranslation(JSONObject topicObject) {
    if (topicObject == null || !topicObject.has("nameTranslation")) {
      return null;
    }
    try {
      JSONObject translationObj = topicObject.optJSONObject("nameTranslation");
      if (translationObj == null) {
        return null;
      }
      Map<String, String> nameTranslationMap = new HashMap<>();
      Iterator<String> keys = translationObj.keys();
      while (keys.hasNext()) {
        String key = keys.next();
        nameTranslationMap.put(key, translationObj.optString(key));
      }
      return nameTranslationMap;
    } catch (Exception e) {
      return null;
    }
  }

  /**
   * Resolves the user-visible topic name: when {@code nameTranslationEnabled} is true, uses the device
   * locale's language code to look up {@code nameTranslation}; otherwise or if no translation exists, uses {@code name}.
   */
  public static String resolveLocalizedDisplayName(JSONObject topicObject) {
    if (topicObject == null) {
      return "";
    }
    String name = topicObject.optString("name");
    if (!topicObject.optBoolean("nameTranslationEnabled", false)) {
      return name;
    }
    Map<String, String> translations = parseNameTranslation(topicObject);
    if (translations == null || translations.isEmpty()) {
      return name;
    }
    String language = Locale.getDefault().getLanguage();
    String translated = translations.get(language);
    if (translated != null && !translated.isEmpty()) {
      return translated;
    }
    return name;
  }
}
