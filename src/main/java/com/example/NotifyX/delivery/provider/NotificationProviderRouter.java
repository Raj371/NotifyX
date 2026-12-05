
package com.example.NotifyX.delivery.provider;

import com.example.NotifyX.preference.entity.NotificationChannel;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class NotificationProviderRouter {

    private final Map<NotificationChannel, NotificationProvider> providers;

    public NotificationProviderRouter(
            List<NotificationProvider> providerList
    ) {
        this.providers = new EnumMap<>(NotificationChannel.class);

        for (NotificationProvider provider : providerList) {

            NotificationChannel channel = provider.getChannel();

            if (providers.containsKey(channel)) {
                throw new IllegalStateException(
                        "Multiple providers configured for channel: "
                                + channel
                );
            }

            providers.put(channel, provider);
        }
    }

    public NotificationProvider getProvider(
            NotificationChannel channel
    ) {
        NotificationProvider provider = providers.get(channel);

        if (provider == null) {
            throw new IllegalStateException(
                    "No provider configured for channel: " + channel
            );
        }

        return provider;
    }
}
