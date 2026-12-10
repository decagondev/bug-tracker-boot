/**
 * The composition root: wiring that needs to see inside several modules at once, such as
 * {@link com.legacytonew.bugzooky.bootstrap.DevDataSeeder}. Besides a module itself, this is the only
 * package that may use a module's repository ports ({@code ModuleRulesTest}). It holds no business
 * rules, and nothing depends on it.
 */
package com.legacytonew.bugzooky.bootstrap;
