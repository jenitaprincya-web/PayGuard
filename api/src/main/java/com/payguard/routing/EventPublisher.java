package com.payguard.routing;

import com.payguard.common.model.PaymentEvent;

public interface EventPublisher {

    /**
     * Publishes the normalized event to the appropriate downstream queue and returns the queue name.
     */
    String publish(PaymentEvent event);
}
