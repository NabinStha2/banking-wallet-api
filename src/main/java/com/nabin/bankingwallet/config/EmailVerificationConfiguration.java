package com.nabin.bankingwallet.config;

import com.nabin.bankingwallet.auth.verification.EmailVerificationProperties;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(EmailVerificationProperties.class)
public class EmailVerificationConfiguration {
}
