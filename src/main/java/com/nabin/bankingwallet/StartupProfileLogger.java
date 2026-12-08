package com.nabin.bankingwallet;

import lombok.RequiredArgsConstructor;

import org.jspecify.annotations.NonNull;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
@RequiredArgsConstructor
public class StartupProfileLogger implements ApplicationRunner {

    private final Environment environment;

    @Override
    public void run(@NonNull ApplicationArguments args) {
        System.out.println(
                "Active profiles: " +
                Arrays.toString(environment.getActiveProfiles())
                          );
    }
}