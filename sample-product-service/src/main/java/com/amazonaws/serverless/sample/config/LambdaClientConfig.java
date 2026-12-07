// Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
// SPDX-License-Identifier: MIT-0

package com.amazonaws.serverless.sample.config;

import software.amazon.awssdk.awscore.client.builder.AwsClientBuilder;
import software.amazon.awssdk.awscore.client.builder.AwsSyncClientBuilder;
import software.amazon.awssdk.core.SdkSystemSetting;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;

/**
 * Applies the AWS SDK for Java 2.x settings recommended for Lambda startup to a
 * service client builder. See "Reduce SDK startup time for AWS Lambda" in the
 * AWS SDK for Java 2.x Developer Guide.
 *
 * <ul>
 *   <li>Region from the AWS_REGION variable that Lambda sets, which skips the SDK's
 *       region lookup chain. When the variable is absent (for example, in unit
 *       tests), the SDK's default lookup applies.</li>
 *   <li>Credentials from {@link LambdaCredentials}, which works on demand and with
 *       SnapStart.</li>
 *   <li>The lightweight URL connection HTTP client. The Apache and Netty clients are
 *       excluded from the deployment package in pom.xml.</li>
 * </ul>
 */
public final class LambdaClientConfig {

    private LambdaClientConfig() {
    }

    public static <B extends AwsClientBuilder<B, ?> & AwsSyncClientBuilder<B, ?>> B apply(B builder) {
        String region = System.getenv(SdkSystemSetting.AWS_REGION.environmentVariable());
        if (region != null && !region.isBlank()) {
            builder.region(Region.of(region));
        }
        return builder
                .credentialsProvider(LambdaCredentials.provider())
                .httpClientBuilder(UrlConnectionHttpClient.builder());
    }
}
