// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package com.amazonaws.serverless.sample.controller;

/**
 * Thrown by a controller when the requested resource doesn't exist.
 * The Lambda handler maps it to HTTP 404, separately from {@code RouteException},
 * which the handler maps to 404 when no route matches and to 400 when a controller
 * throws it for invalid input.
 */
public class NotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
