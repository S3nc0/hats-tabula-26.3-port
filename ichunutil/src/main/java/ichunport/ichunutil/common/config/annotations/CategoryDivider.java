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
public @interface CategoryDivider
{
    String name() default "general"; //localization defaults to config.<modid>.cat.<name>.desc

    String comment() default "undefined"; //Unlocalized comment

    boolean showInGui() default true; //if false then the category is hidden. Used for eg CCI credentials

    boolean notifyIfHidden() default true;
}
