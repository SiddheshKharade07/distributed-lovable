package com.hnkharade.distributed_lovable.account_service.dto.auth;

public record AuthResponse(
        String token,
        UserProfileResponse user
) {
}

//dummy: new AuthResponse("token", new UserProfileResponse());
//This is how you can create the object of it