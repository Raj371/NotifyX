
package com.example.NotifyX.delivery.provider;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.preference.entity.NotificationChannel;

public interface NotificationProvider {

    NotificationChannel getChannel();

    String send(Notification notification, Delivery delivery)
            throws Exception;
}
