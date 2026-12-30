package com.hnkharade.distributed_lovable.account_service.mapper;

import com.hnkharade.distributed_lovable.account_service.dto.subscription.SubscriptionResponse;
import com.hnkharade.distributed_lovable.account_service.entity.Subscription;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SubscriptionMapper {

    SubscriptionResponse toSubscriptionResponse(Subscription subscription);

}
