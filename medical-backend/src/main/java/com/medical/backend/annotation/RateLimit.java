package com.medical.backend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    // Overall limit for this API interface (req/sec)
    int apiCapacity() default 100;

    int apiRate() default 100;

    // Per-user limit for this API interface (req/sec)
    int userCapacity() default 10;

    int userRate() default 10;
}
