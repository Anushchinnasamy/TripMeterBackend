package com.tripmeter.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Injects the authenticated rider's id, taken from the validated JWT's
 * subject claim. Never from a request body or path variable - there is no
 * other way to populate this parameter.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface CurrentRider {
}
