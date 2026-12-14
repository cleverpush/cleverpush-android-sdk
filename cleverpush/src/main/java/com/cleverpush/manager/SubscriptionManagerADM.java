package com.cleverpush.manager;

import static com.cleverpush.Constants.LOG_TAG;

import android.content.Context;

import com.amazon.device.messaging.ADM;

import com.cleverpush.CleverPush;
import com.cleverpush.listener.SubscribedCallbackListener;
import com.cleverpush.util.Logger;

import org.json.JSONObject;

public class SubscriptionManagerADM extends SubscriptionManagerBase {

  public SubscriptionManagerADM(Context context) {
    this(context, null);
  }

  public SubscriptionManagerADM(Context context, CleverPush cleverPush) {
    super(context, SubscriptionManagerType.ADM, cleverPush);
  }

  @Override
  public void subscribe(JSONObject channelConfig, final SubscribedCallbackListener subscribedListener) {
    this.lastChannelConfig = channelConfig;
    Context context = this.context;
    new Thread(() -> {
      final ADM adm = new ADM(context);
      String registrationId = adm.getRegistrationId();
      if (registrationId == null) {
        adm.startRegister();
      } else {
        Logger.d(LOG_TAG, "ADM Already registered with ID:" + registrationId);
        this.syncSubscription(registrationId, subscribedListener);
      }
    }).start();
  }

  @Override
  public void checkChangedPushToken(JSONObject channelConfig, String changedToken) {
    this.lastChannelConfig = channelConfig;
  }
}
