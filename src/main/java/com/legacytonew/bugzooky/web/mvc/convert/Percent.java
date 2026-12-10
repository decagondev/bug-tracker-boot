package com.legacytonew.bugzooky.web.mvc.convert;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * A form field entered and shown as a percentage and held as a fraction (0.5 for 50 %), like the legacy
 * {@code formatType="percentage"} with Stripes' {@code PercentageTypeConverter} (BHV-024). See
 * {@link PercentFormatter}.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
public @interface Percent {
}
