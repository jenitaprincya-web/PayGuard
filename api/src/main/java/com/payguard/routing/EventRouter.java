package com.payguard.routing;

import com.payguard.common.model.PaymentEvent;

public interface EventRouter {

    RoutingResult route(PaymentEvent event, String rawPayload);
}
