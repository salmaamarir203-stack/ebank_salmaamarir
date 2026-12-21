package com.ma.analytics;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OperationEvent(String operationId, String accountId, String type,
                             double amount, double balanceAfter, String occurredAt) {}