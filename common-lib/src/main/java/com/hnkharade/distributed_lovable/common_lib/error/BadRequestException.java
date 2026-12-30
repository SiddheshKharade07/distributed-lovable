package com.hnkharade.distributed_lovable.common_lib.error;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@AllArgsConstructor
@RequiredArgsConstructor
public class BadRequestException extends RuntimeException {
    private String message;
}
