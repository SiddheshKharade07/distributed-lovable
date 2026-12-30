package com.hnkharade.distributed_lovable.account_service.service;

import com.hnkharade.distributed_lovable.account_service.dto.subscription.SubscriptionResponse;
import com.hnkharade.distributed_lovable.common_lib.dto.PlanDto;
import com.hnkharade.distributed_lovable.common_lib.enums.SubscriptionStatus;

import java.time.Instant;

public interface SubscriptionService {
    SubscriptionResponse getCurrentSubscription();

    void activateSubscription(Long userId, Long planId, String gatewaySubscriptionId, String customerId);

    void updateSubscription(String gatewaySubscriptionId, SubscriptionStatus status, Instant periodStart, Instant periodEnd, Boolean cancelAtPeriodEnd, Long planId);

    void cancelSubscription(String gatewaySubscriptionId);

    void renewSubscriptionPeriod(String gatewaySubscriptionId, Instant periodStart, Instant periodEnd);

    void markSubscriptionPassDue(String gatewaySubscriptionId);

    PlanDto getCurrentSubscribedPlanByUser();
}
