/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.config.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Prop
{
    boolean needsRestart() default false;

    boolean intBool() default false;

    double min() default -Double.MAX_VALUE; // Double.MIN_VALUE is the smallest POSITIVE non-zero value that a double can hold

    double max() default Double.MAX_VALUE;

    String[] values() default ""; //Only used for Strings

    String validator() default "undefined"; //points to method in within class that takes an Object as first argument and returns a boolean

    String comment() default "undefined"; //comment override

    String guiElementOverride() default "";

    boolean skip() default false; //true if config handling is done somewhere else
}
