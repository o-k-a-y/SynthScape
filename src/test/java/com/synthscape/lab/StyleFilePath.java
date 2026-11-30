package com.synthscape.lab;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import javax.inject.Qualifier;

/**
 * Marks the path of the style file that the lab reloads.
 */
@Qualifier
@Retention(RetentionPolicy.RUNTIME)
@interface StyleFilePath
{
}
